<script setup>
import { nextTick, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  createSession,
  deleteSession,
  getHealth,
  getSession,
  listSessions,
  streamChat,
} from '../api/chat'
import { logout } from '../api/auth'
import { ApiError, getUsername } from '../api/http'
import CitationList from '../components/CitationList.vue'
import ConfirmActionDialog from '../components/ConfirmActionDialog.vue'
import ToolResultCard from '../components/ToolResultCard.vue'

const router = useRouter()
const username = getUsername()
const chips = ['超时多久自动关单？', '查一下我的订单', '信用分低于 60 会怎样？', '帮我取消待支付订单']
const ACTION_STATUS_TEXT = {
  CONFIRMED: '已确认/已执行',
  EXPIRED: '确认已过期，请重新发起',
}
const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 8)

// 会话历史已迁移至服务端持久化：清理旧版 localStorage 缓存键，不再从中读取或写入消息历史（token / user 键保留不动）。
if (username) {
  try {
    localStorage.removeItem(`itsa_chat_${username}`)
  } catch {}
}

const sessions = ref([])
const sessionsLoading = ref(false)
const sessionsError = ref('')
const creatingSession = ref(false)
const deletingId = ref('')
const sidebarOpen = ref(false)

const sessionId = ref('')
const messages = ref([])
const messagesLoading = ref(false)
const messagesError = ref('')
const input = ref('')
const sending = ref(false)
const pending = ref(null)
const mock = ref(false)
const listEl = ref(null)

let controller = null
let detailSeq = 0
let listSeq = 0

const scrollToBottom = () =>
  nextTick(() => {
    if (listEl.value) listEl.value.scrollTop = listEl.value.scrollHeight
  })

watch(
  messages,
  () => {
    const el = listEl.value
    if (el && el.scrollHeight - el.scrollTop - el.clientHeight < 80) scrollToBottom()
  },
  { deep: true },
)

onMounted(() => {
  getHealth().then((health) => (mock.value = health?.mode === 'mock')).catch(() => {})
  loadSessions({ autoSelect: true })
})
onUnmounted(() => {
  detailSeq++
  listSeq++
  controller?.abort()
})

function sessionTitle(session) {
  const t = session?.title?.trim()
  return t || '新对话'
}

function formatTime(iso) {
  if (!iso) return ''
  const ms = Date.parse(String(iso).replace(/(\.\d{3})\d+/, '$1'))
  if (Number.isNaN(ms)) return ''
  const diff = Date.now() - ms
  if (diff >= 0 && diff < 60_000) return '刚刚'
  if (diff >= 0 && diff < 3_600_000) return `${Math.floor(diff / 60_000)} 分钟前`
  const date = new Date(ms)
  const now = new Date()
  const hm = `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
  const startToday = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime()
  if (ms >= startToday) return hm
  if (ms >= startToday - 86_400_000) return `昨天 ${hm}`
  if (date.getFullYear() === now.getFullYear()) return `${date.getMonth() + 1}月${date.getDate()}日`
  return `${date.getFullYear()}/${date.getMonth() + 1}/${date.getDate()}`
}

function normalizeToolResult(raw) {
  if (raw == null) return null
  let obj = raw
  if (typeof obj === 'string') {
    try {
      obj = JSON.parse(obj)
    } catch {
      return { tool: '', result: obj }
    }
  }
  if (obj && typeof obj === 'object' && !Array.isArray(obj) && ('tool' in obj || 'result' in obj)) {
    return {
      tool: obj.tool || '',
      result: obj.result !== undefined ? obj.result : obj,
    }
  }
  return { tool: '', result: obj }
}

function mapHistoryMessages(rawList) {
  const mapped = []
  for (const m of rawList || []) {
    if (m.role === 'user') {
      mapped.push({ id: m.id ?? uid(), role: 'user', text: m.content || '' })
      continue
    }
    const toolNorm = normalizeToolResult(m.toolResult)
    const pendingAction = m.pendingAction?.actionId ? m.pendingAction : null
    const pendingActionStatus = m.pendingActionStatus || null
    const citations = Array.isArray(m.citations) ? m.citations : []
    const text = m.content || ''
    const hasBody = Boolean(text || citations.length || pendingAction || pendingActionStatus)
    const assistantMsg = hasBody
      ? {
          id: m.id ?? uid(),
          role: 'assistant',
          text,
          citations,
          error: '',
          streaming: false,
          pendingAction,
          pendingActionStatus,
        }
      : null
    const toolMsg = toolNorm
      ? {
          id: `${m.id ?? uid()}-tool`,
          role: 'tool',
          tool: toolNorm.tool,
          result: toolNorm.result,
          done:
            toolNorm.tool === 'cancel_order' &&
            (pendingActionStatus === 'CONFIRMED' ||
              toolNorm.result?.success === true ||
              toolNorm.result?.status === 'CANCELLED'),
        }
      : null

    if (assistantMsg && toolMsg) {
      if (assistantMsg.text) mapped.push(assistantMsg, toolMsg)
      else mapped.push(toolMsg, assistantMsg)
    } else if (assistantMsg) {
      mapped.push(assistantMsg)
    } else if (toolMsg) {
      mapped.push(toolMsg)
    }
  }
  return mapped
}

async function loadSessions({ autoSelect = false } = {}) {
  const seq = ++listSeq
  sessionsLoading.value = true
  sessionsError.value = ''
  try {
    const list = await listSessions()
    if (seq !== listSeq) return
    sessions.value = Array.isArray(list) ? list : []
    if (autoSelect && sessions.value.length > 0 && !sessionId.value) {
      await selectSession(sessions.value[0].id)
    }
  } catch (e) {
    if (seq !== listSeq) return
    sessionsError.value = e instanceof ApiError ? e.message : '加载会话列表失败'
  } finally {
    if (seq === listSeq) sessionsLoading.value = false
  }
}

async function refreshSessionsQuietly() {
  const seq = ++listSeq
  try {
    const list = await listSessions()
    if (seq !== listSeq) return
    sessions.value = Array.isArray(list) ? list : []
    sessionsError.value = ''
  } catch {
    // 静默刷新失败不打断当前对话，可在侧栏手动重试
  }
}

// 流式生成期间禁止切换、新建或删除会话，防止不同会话的消息流交叉串话；用户可先点击「停止」再切换。
async function selectSession(id) {
  if (!id || sending.value) return
  const seq = ++detailSeq
  sessionId.value = id
  pending.value = null
  messagesError.value = ''
  messagesLoading.value = true
  sidebarOpen.value = false
  try {
    const detail = await getSession(id)
    if (seq !== detailSeq) return
    sessionId.value = detail?.id || id
    messages.value = mapHistoryMessages(detail?.messages)
    scrollToBottom()
  } catch (e) {
    if (seq !== detailSeq) return
    messages.value = []
    messagesError.value = e instanceof ApiError ? e.message : '加载会话详情失败'
  } finally {
    if (seq === detailSeq) messagesLoading.value = false
  }
}

// 新建会话方案：点击「新对话」立即调用 POST /agent-api/api/sessions 创建空会话并切换，保证侧栏列表与后端一致。
async function newChat() {
  if (sending.value || creatingSession.value) return
  creatingSession.value = true
  sessionsError.value = ''
  try {
    const created = await createSession()
    detailSeq++
    if (created?.id) {
      sessions.value = [created, ...sessions.value.filter((s) => s.id !== created.id)]
      sessionId.value = created.id
    } else {
      sessionId.value = ''
    }
    messages.value = []
    messagesError.value = ''
    messagesLoading.value = false
    pending.value = null
    sidebarOpen.value = false
  } catch (e) {
    sessionsError.value = e instanceof ApiError ? e.message : '创建新对话失败'
  } finally {
    creatingSession.value = false
  }
}

async function removeSession(session) {
  if (!session?.id || sending.value || deletingId.value) return
  if (!window.confirm(`确定删除会话“${sessionTitle(session)}”吗？删除后不可恢复。`)) return
  deletingId.value = session.id
  sessionsError.value = ''
  try {
    await deleteSession(session.id)
    const idx = sessions.value.findIndex((s) => s.id === session.id)
    const nextList = sessions.value.filter((s) => s.id !== session.id)
    sessions.value = nextList
    if (sessionId.value === session.id) {
      pending.value = null
      messagesError.value = ''
      const nextSession = nextList[idx] || nextList[idx - 1] || null
      if (nextSession) {
        await selectSession(nextSession.id)
      } else {
        detailSeq++
        sessionId.value = ''
        messages.value = []
      }
    }
  } catch (e) {
    sessionsError.value = e instanceof ApiError ? e.message : '删除会话失败'
  } finally {
    deletingId.value = ''
  }
}

function addTool(bot, tool, result) {
  const index = messages.value.indexOf(bot)
  messages.value.splice(bot.text ? index + 1 : index, 0, { id: uid(), role: 'tool', tool, result })
}

function attachPending(bot, action) {
  if (!action?.actionId || bot.pendingAction?.actionId === action.actionId) return
  bot.pendingAction = action
  bot.pendingActionStatus = 'PENDING'
  pending.value = { messageId: bot.id, action }
}

function openPendingDialog(msg) {
  if (msg.pendingActionStatus !== 'PENDING' || !msg.pendingAction?.actionId) return
  pending.value = { messageId: msg.id, action: msg.pendingAction }
}

function updatePendingStatus(messageId, status) {
  if (!messageId || !status) return
  const msg = messages.value.find((m) => m.id === messageId)
  if (msg) msg.pendingActionStatus = status
}

async function send(preset) {
  const text = (preset ?? input.value).trim()
  if (!text || sending.value || messagesLoading.value) return
  if (preset === undefined) input.value = ''
  messagesError.value = ''
  sending.value = true
  const ctrl = (controller = new AbortController())
  const bot = reactive({
    id: uid(),
    role: 'assistant',
    text: '',
    citations: [],
    error: '',
    streaming: true,
    pendingAction: null,
    pendingActionStatus: null,
  })
  messages.value.push({ id: uid(), role: 'user', text }, bot)
  scrollToBottom()
  let gotTool = false
  let gotPending = false
  let completed = false
  const onEvent = (event, data) => {
    if (ctrl.signal.aborted) return
    if (event === 'delta') bot.text += data?.text || ''
    else if (event === 'citations') bot.citations = data?.citations || []
    else if (event === 'tool_result') {
      gotTool = true
      addTool(bot, data?.tool || '', data?.result ?? data)
    } else if (event === 'pending_action' && data?.actionId) {
      gotPending = true
      attachPending(bot, data)
    } else if (event === 'done') {
      completed = true
      if (data?.sessionId) sessionId.value = data.sessionId
      if (!bot.text) bot.text = data?.reply || ''
      if (!bot.citations.length) bot.citations = data?.citations || []
      if (!gotTool && data?.toolResult != null) {
        addTool(bot, data.toolResult.tool || '', data.toolResult.result ?? data.toolResult)
      }
      if (!gotPending && data?.pendingAction?.actionId) attachPending(bot, data.pendingAction)
    } else if (event === 'error') {
      bot.error = data?.message || data?.error || '生成回复失败'
      if (data?.error === 'UNAUTHORIZED') {
        window.alert('登录已过期，请重新登录')
        exit()
      }
    }
  }
  try {
    await streamChat({ sessionId: sessionId.value, message: text, signal: ctrl.signal }, onEvent)
    if (completed) refreshSessionsQuietly()
  } catch (e) {
    if (e.name !== 'AbortError') {
      bot.error = e instanceof ApiError ? e.message : '网络异常，回复可能不完整'
      if (e.code === 'UNAUTHORIZED') window.alert(e.message)
    }
  } finally {
    bot.streaming = false
    const index = messages.value.indexOf(bot)
    if (
      index >= 0 &&
      !bot.text &&
      !bot.error &&
      !bot.citations.length &&
      !bot.pendingAction &&
      !bot.pendingActionStatus
    ) {
      messages.value.splice(index, 1)
    }
    if (controller === ctrl) {
      controller = null
      sending.value = false
    }
  }
}

function stopStream() {
  if (!controller) return
  controller.abort()
  controller = null
  sending.value = false
  messages.value.forEach((m) => {
    if (m.streaming) m.streaming = false
  })
}

function onKeydown(e) {
  if (e.key !== 'Enter' || e.shiftKey || e.isComposing || e.keyCode === 229) return
  e.preventDefault()
  send()
}

function onConfirmed(result) {
  updatePendingStatus(pending.value?.messageId, 'CONFIRMED')
  messages.value.push({ id: uid(), role: 'tool', tool: 'cancel_order', result, done: true })
  pending.value = null
  scrollToBottom()
  refreshSessionsQuietly()
}

function actionStatusLabel(msg) {
  return ACTION_STATUS_TEXT[msg.pendingActionStatus] || '该操作已处理'
}

function exit() {
  detailSeq++
  listSeq++
  controller?.abort()
  logout()
  router.replace('/login')
}
</script>

<template>
  <div class="layout" @keydown.esc="sidebarOpen = false">
    <div v-if="sidebarOpen" class="sidebar-mask" @click="sidebarOpen = false"></div>

    <aside class="sidebar" :class="{ open: sidebarOpen }" aria-label="历史会话">
      <div class="sidebar-head">
        <strong>历史会话</strong>
        <button class="btn primary small" :disabled="sending || creatingSession" @click="newChat">
          {{ creatingSession ? '创建中…' : '+ 新对话' }}
        </button>
        <button class="btn small close-drawer" aria-label="关闭会话列表" @click="sidebarOpen = false">关闭</button>
      </div>

      <div class="sidebar-body">
        <p v-if="sessionsLoading && !sessions.length" class="sidebar-hint">加载会话中…</p>

        <div v-else-if="sessionsError" class="sidebar-error" role="alert">
          <p class="error">{{ sessionsError }}</p>
          <button class="btn small" @click="loadSessions({ autoSelect: !sessionId })">重试</button>
        </div>

        <p v-else-if="!sessions.length" class="sidebar-hint">暂无历史会话，点击“新对话”或直接提问即可开始。</p>

        <ul v-else class="session-list">
          <li
            v-for="s in sessions"
            :key="s.id"
            class="session-item"
            :class="{ active: s.id === sessionId, disabled: sending }"
          >
            <button
              type="button"
              class="session-pick"
              :disabled="sending"
              @click="selectSession(s.id)"
            >
              <span class="session-title">{{ sessionTitle(s) }}</span>
              <span class="session-meta">
                <span>{{ formatTime(s.updatedAt) }}</span>
                <span>{{ s.messageCount ?? 0 }} 条消息</span>
              </span>
            </button>
            <button
              type="button"
              class="session-del"
              :disabled="sending || deletingId === s.id"
              :aria-label="`删除会话 ${sessionTitle(s)}`"
              @click.stop="removeSession(s)"
            >
              {{ deletingId === s.id ? '…' : '删除' }}
            </button>
          </li>
        </ul>
      </div>
    </aside>

    <div class="chat">
      <header>
        <button class="btn small menu-btn" aria-label="打开会话列表" @click="sidebarOpen = true">历史</button>
        <strong class="brand">旧物新主 · 智能客服</strong>
        <span v-if="mock" class="badge">演示模式</span>
        <span class="who">{{ username }}</span>
        <button class="btn" :disabled="sending || creatingSession" @click="newChat">新对话</button>
        <button class="btn" @click="exit">退出登录</button>
      </header>

      <main ref="listEl" class="list">
        <div class="list-inner">
          <div v-if="messagesLoading" class="card welcome">
            <div class="loading" role="status"><i></i>加载会话记录中…</div>
          </div>

          <div v-else-if="messagesError" class="card welcome" role="alert">
            <p class="error">{{ messagesError }}</p>
            <button v-if="sessionId" class="btn small retry-btn" @click="selectSession(sessionId)">重试</button>
          </div>

          <div v-else-if="!messages.length" class="card welcome">
            <h2>你好，我是旧物新主智能客服</h2>
            <p>我可以查订单、查商品、解答平台规则，也能帮你取消待支付订单（执行前需要你确认）。</p>
          </div>

          <template v-else>
            <div v-for="m in messages" :key="m.id" :class="['msg', m.role]">
              <ToolResultCard v-if="m.role === 'tool'" class="side" :tool="m.tool" :result="m.result" :done="m.done" />
              <template v-else>
                <div class="card bubble">
                  <span class="text">{{ m.text }}</span>
                  <div v-if="m.streaming" class="loading" role="status"><i></i>生成中…</div>
                  <p v-if="m.error" class="error" role="alert">{{ m.error }}</p>
                </div>
                <CitationList v-if="m.citations?.length" class="side" :citations="m.citations" />
                <div v-if="m.pendingAction || m.pendingActionStatus" class="action-note">
                  <button
                    v-if="m.pendingActionStatus === 'PENDING' && m.pendingAction?.actionId"
                    type="button"
                    class="link-btn"
                    @click="openPendingDialog(m)"
                  >
                    查看待确认的取消操作
                  </button>
                  <span v-else-if="m.pendingActionStatus">{{ actionStatusLabel(m) }}</span>
                </div>
              </template>
            </div>
          </template>
        </div>
      </main>

      <footer>
        <div class="footer-inner">
          <div class="chips">
            <button v-for="c in chips" :key="c" class="chip" :disabled="sending || messagesLoading" @click="send(c)">{{ c }}</button>
          </div>
          <div class="composer">
            <textarea
              v-model="input"
              rows="2"
              placeholder="输入问题，Enter 发送，Shift+Enter 换行"
              aria-label="输入问题"
              :disabled="sending || messagesLoading"
              @keydown="onKeydown"
            ></textarea>
            <button v-if="sending" class="btn" @click="stopStream">停止</button>
            <button v-else class="btn primary" :disabled="messagesLoading || !input.trim()" @click="send()">发送</button>
          </div>
        </div>
      </footer>

      <ConfirmActionDialog
        v-if="pending"
        :key="pending.action.actionId"
        :action="pending.action"
        @confirmed="onConfirmed"
        @status="(status) => updatePendingStatus(pending?.messageId, status)"
        @close="pending = null"
      />
    </div>
  </div>
</template>

<style scoped>
.layout { display: flex; height: 100%; height: 100dvh; overflow: hidden; }
.sidebar-mask { display: none; }
.sidebar {
  width: 272px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  background: #fff;
  border-right: 1px solid var(--border);
}
.sidebar-head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px;
  border-bottom: 1px solid var(--border);
}
.sidebar-head strong { margin-right: auto; font-size: 15px; }
.sidebar-body { flex: 1; min-height: 0; overflow-y: auto; padding: 10px; }
.sidebar-hint { margin: 16px 6px; color: var(--muted); font-size: 13px; text-align: center; }
.sidebar-error { display: flex; flex-direction: column; align-items: flex-start; gap: 8px; padding: 8px; }
.session-list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 6px; }
.session-item {
  display: flex;
  align-items: center;
  gap: 4px;
  border: 1px solid transparent;
  border-radius: var(--radius);
  padding: 2px 4px 2px 2px;
  transition: background-color 0.15s;
}
.session-item:hover { background: var(--bg); }
.session-item.active { background: #eff6ff; border-color: #bfdbfe; }
.session-item.disabled { opacity: 0.7; }
.session-pick {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 7px 8px;
  border: 0;
  background: transparent;
  color: inherit;
  text-align: left;
  cursor: pointer;
}
.session-pick:disabled { cursor: not-allowed; }
.session-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
  font-weight: 500;
}
.session-meta { display: flex; justify-content: space-between; gap: 8px; font-size: 12px; color: var(--muted); }
.session-del {
  flex-shrink: 0;
  padding: 4px 6px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--muted);
  font-size: 12px;
  cursor: pointer;
}
.session-del:hover:not(:disabled) { color: var(--danger); background: #fef2f2; }
.session-del:disabled { opacity: 0.5; cursor: not-allowed; }

.small { padding: 5px 10px; font-size: 13px; }
.menu-btn,
.close-drawer { display: none; }

.chat { flex: 1; min-width: 0; display: flex; flex-direction: column; height: 100%; }
header { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; padding: 10px 14px; background: #fff; border-bottom: 1px solid var(--border); }
.brand { margin-right: auto; }
.badge { padding: 0 8px; font-size: 12px; color: #92400e; background: #fef3c7; border-radius: var(--radius); }
.who { color: var(--muted); }
.list { flex: 1; min-height: 0; overflow-y: auto; padding: 16px 12px; }
.list-inner,
.footer-inner { max-width: 820px; width: 100%; margin: 0 auto; }
.welcome h2 { margin: 0; font-size: 18px; }
.welcome p { margin: 8px 0 0; color: var(--muted); }
.retry-btn { margin-top: 10px; }
.msg { display: flex; flex-direction: column; align-items: flex-start; margin-bottom: 12px; }
.msg.user { align-items: flex-end; }
.bubble { max-width: 85%; overflow-wrap: anywhere; }
.user .bubble { background: var(--primary); border-color: var(--primary); color: #fff; }
.text { white-space: pre-wrap; }
.side { width: 85%; }
.action-note { margin-top: 6px; font-size: 13px; color: var(--muted); }
.link-btn { padding: 0; border: 0; background: none; color: var(--primary); cursor: pointer; text-decoration: underline; }
.loading { display: flex; align-items: center; gap: 6px; color: var(--muted); font-size: 13px; }
.loading i { width: 12px; height: 12px; border: 2px solid var(--border); border-top-color: var(--primary); border-radius: 50%; animation: spin 0.8s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }
footer { padding: 8px 12px calc(12px + env(safe-area-inset-bottom)); }
.chips { display: flex; gap: 8px; overflow-x: auto; padding-bottom: 8px; }
.composer { display: flex; align-items: flex-end; gap: 8px; }
.composer textarea { flex: 1; resize: none; }

@media (max-width: 768px) {
  .menu-btn,
  .close-drawer { display: inline-flex; }
  .sidebar-mask {
    display: block;
    position: fixed;
    inset: 0;
    z-index: 7;
    background: rgb(17 24 39 / 40%);
  }
  .sidebar {
    position: fixed;
    top: 0;
    bottom: 0;
    left: 0;
    z-index: 8;
    width: min(82vw, 300px);
    transform: translateX(-100%);
    transition: transform 0.2s ease;
    box-shadow: 0 10px 30px rgb(0 0 0 / 15%);
  }
  .sidebar.open { transform: translateX(0); }
}
</style>
