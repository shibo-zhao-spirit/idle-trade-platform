<template>
  <template v-if="!hiddenRoute">
    <button v-if="!open" type="button" class="sc-fab" @click="openChat('support')">
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
           stroke-width="2" stroke-linejoin="round" aria-hidden="true">
        <path d="M4 5h16v11H9l-5 4z" />
      </svg>
      智能客服
    </button>

    <section v-else class="sc-panel" role="dialog" :aria-label="sceneMeta.title" @keydown.esc="onEscape">
      <header class="sc-header">
        <h2>{{ current.viewMode === 'history' ? '历史会话' : sceneMeta.title }}</h2>
        <span v-if="mode === 'mock' && current.viewMode === 'chat'" class="sc-badge">演示模式</span>
        <button type="button" class="sc-text-btn sc-history-btn" @click="toggleHistory">
          {{ current.viewMode === 'history' ? '返回对话' : '历史' }}
        </button>
        <button
          type="button"
          class="sc-text-btn"
          :disabled="sending || creatingSession"
          @click="newSession"
        >
          {{ creatingSession ? '创建中…' : '新对话' }}
        </button>
        <button type="button" class="sc-close" aria-label="关闭" @click="open = false">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" aria-hidden="true">
            <path d="M6 6l12 12M18 6L6 18" />
          </svg>
        </button>
      </header>

      <div v-if="current.viewMode === 'history'" class="sc-history">
        <p v-if="sending" class="sc-history-tip">正在回复中，请先停止生成后再切换或删除会话。</p>
        <p v-if="current.sessionsLoading && !current.sessions.length" class="sc-empty">加载会话中…</p>
        <div v-else-if="current.sessionsError" class="sc-history-error" role="alert">
          <span>{{ current.sessionsError }}</span>
          <button type="button" class="sc-text-btn" @click="loadSessions(scene)">重试</button>
        </div>
        <p v-else-if="!current.sessions.length" class="sc-empty">暂无历史会话，点击“新对话”或返回直接提问。</p>
        <ul v-else class="sc-session-list">
          <li
            v-for="s in current.sessions"
            :key="s.id"
            class="sc-session-item"
            :class="{ active: s.id === current.sessionId, disabled: sending }"
          >
            <button
              type="button"
              class="sc-session-pick"
              :disabled="sending"
              @click="selectSession(s.id)"
            >
              <span class="sc-session-title">{{ sessionTitle(s) }}</span>
              <span class="sc-session-meta">
                <span>{{ formatTime(s.updatedAt) }}</span>
                <span>{{ s.messageCount ?? 0 }} 条消息</span>
              </span>
            </button>
            <button
              type="button"
              class="sc-session-del"
              :disabled="sending || deletingId === s.id"
              :aria-label="`删除会话 ${sessionTitle(s)}`"
              @click.stop="removeSession(s)"
            >
              {{ deletingId === s.id ? '…' : '删除' }}
            </button>
          </li>
        </ul>
      </div>

      <template v-else>
        <div ref="listEl" class="sc-list" @scroll.passive="onScroll">
          <p v-if="current.messagesLoading" class="sc-empty">加载会话记录中…</p>
          <div v-else-if="current.messagesError" class="sc-history-error" role="alert">
            <span>{{ current.messagesError }}</span>
            <button v-if="current.sessionId" type="button" class="sc-text-btn" @click="selectSession(current.sessionId)">
              重试
            </button>
          </div>
          <p v-else-if="!current.messages.length" class="sc-empty">
            {{ sceneMeta.emptyText }}
          </p>

          <template v-else>
            <div v-for="m in current.messages" :key="m.id" class="sc-row" :class="m.role">
              <div class="sc-msg">
                <p v-if="m.text" class="sc-bubble">{{ m.text }}</p>
                <SellerDraftCard
                  v-for="(draftItem, index) in m.drafts"
                  :key="`draft-${index}`"
                  :draft="draftItem"
                  @apply="applySellerDraft"
                />
                <ToolResultCard
                  v-for="(item, index) in m.toolResults"
                  :key="index"
                  :tool="item.tool"
                  :result="item.result"
                  :title="m.resultTitle"
                />
                <CitationList v-if="m.citations.length" :citations="m.citations" />

                <div v-if="m.pendingAction" class="sc-note">
                  <template v-if="m.pendingAction.state === 'waiting'">
                    <p v-if="isManualPublishOnly(m.pendingAction, scene)" class="sc-manual-tip">
                      请在发布页核对表单后手动点击「确认发布」发布（有草稿卡片时可先点「填入发布表单」，避免与表单发布双写）。
                    </p>
                    <button v-else type="button" class="sc-text-btn" @click="current.dialogId = m.id">
                      查看待确认的取消操作
                    </button>
                  </template>
                  <span v-else>{{ pendingActionStatusText(m.pendingAction) }}</span>
                </div>

                <p v-if="m.status === 'streaming'" class="sc-note sc-generating" role="status">生成中…</p>
                <p v-else-if="m.status === 'stopped'" class="sc-note">已停止生成</p>
                <div v-else-if="m.status === 'error'" class="sc-error" role="alert">
                  <span>{{ m.error }}</span>
                  <button v-if="m.needLogin" type="button" class="sc-text-btn" @click="handleUnauthorized">
                    重新登录
                  </button>
                </div>
              </div>
            </div>
          </template>
        </div>

        <div class="sc-composer">
          <div class="sc-chips">
            <button v-for="q in sceneMeta.chips" :key="q.label" type="button" class="sc-chip"
                    :disabled="sending || current.messagesLoading" @click="send(q.message)">
              {{ q.label }}
            </button>
          </div>
          <div class="sc-input">
            <textarea
              ref="inputEl"
              v-model="current.draft"
              rows="2"
              aria-label="输入问题"
              :placeholder="sceneMeta.placeholder"
              :disabled="sending || current.messagesLoading"
              @keydown.enter="onEnter"
            ></textarea>
            <button v-if="sending" type="button" class="sc-stop" @click="stopStream">停止</button>
            <button v-else type="button" class="sc-send" :disabled="current.messagesLoading || !current.draft.trim()" @click="send()">发送</button>
          </div>
        </div>
      </template>
    </section>

    <ConfirmActionDialog
      v-if="open && dialogMessage && !isManualPublishOnly(dialogMessage.pendingAction, scene)"
      :key="dialogMessage.id"
      :action="dialogMessage.pendingAction"
      :busy="confirming"
      @confirm="confirmPending"
      @close="current.dialogId = null"
    />
  </template>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  confirmAction,
  createSession,
  deleteSession,
  getHealth,
  getSession,
  handleUnauthorized,
  listSessions,
  streamChat
} from '../api/agent'
import { getToken, getUser } from '../utils/storage'
import {
  OPEN_SELLER_ASSISTANT_EVENT,
  SELLER_DRAFT_EVENT,
  extractSellerDraft,
  filterSessionsByScene,
  getActionKind,
  isSameDraft,
  normalizeScene
} from '../utils/sellerDraft'
import CitationList from './support/CitationList.vue'
import ToolResultCard from './support/ToolResultCard.vue'
import SellerDraftCard from './support/SellerDraftCard.vue'
import ConfirmActionDialog from './support/ConfirmActionDialog.vue'

const SCENE_META = {
  support: {
    title: '智能客服',
    emptyText: '可以问我交易规则、查订单和商品，或取消待支付订单。',
    chips: [
      { label: '超时多久自动关单？', message: '超时多久自动关单？' },
      { label: '查一下我的订单', message: '查一下我的订单' },
      { label: '信用分低于 60 会怎样？', message: '信用分低于 60 会怎样？' },
      { label: '帮我取消待支付订单', message: '帮我取消待支付订单' }
    ],
    placeholder: 'Enter 发送，Shift+Enter 换行'
  },
  seller: {
    title: '卖家助手',
    emptyText:
      '可以帮你写商品标题与描述、给出建议定价、查在售商品。生成内容填入发布表单后，需你核对并手动点击「确认发布」，不会自动发布。',
    chips: [
      { label: '帮我写商品描述', message: '帮我生成商品文案（标题描述）' },
      { label: '这个定价多少合适', message: '这个定价多少合适？请给建议价和价格参考' },
      { label: '查我的在售商品', message: '查我的在售商品（我的商品列表）' }
    ],
    placeholder: '描述商品成色、配件、原价或提问，Enter 发送，Shift+Enter 换行'
  }
}
const ACTION_LABELS = { confirmed: '已确认取消', expired: '确认已过期，请重新发起', used: '该操作已执行过' }

const route = useRoute()
const router = useRouter()

function createSceneState(owner = null) {
  return {
    owner,
    sessionId: null,
    messages: [],
    sessions: [],
    sessionsLoading: false,
    sessionsError: '',
    messagesLoading: false,
    messagesError: '',
    loadedInitialSession: false,
    viewMode: 'chat',
    draft: '',
    dialogId: null,
    listSeq: 0,
    detailSeq: 0
  }
}

const open = ref(false)
const scene = ref('support')
const userId = ref(null)
const sceneStates = reactive({
  support: createSceneState(null),
  seller: createSceneState(null)
})
const creatingSession = ref(false)
const deletingId = ref('')
const sending = ref(false)
const mode = ref('')
const confirming = ref(false)
const listEl = ref(null)
const inputEl = ref(null)

let controller = null
let authTimer = 0
let stickToBottom = true
let lastScrollTop = 0

const hiddenRoute = computed(() => ['/login', '/register'].includes(route.path))
const current = computed(() => sceneStates[scene.value])
const sceneMeta = computed(() => SCENE_META[scene.value] || SCENE_META.support)
const dialogMessage = computed(() =>
  current.value.messages.find((m) => m.id === current.value.dialogId && m.pendingAction)
)

function storageKey(owner) {
  return `campus_trade_agent_chat_${owner}`
}

// 会话历史已迁移至服务端持久化：清理旧版 localStorage 缓存键，不再从中读取或写入消息历史（token / user 键保留不动）。
function clearLegacyStorage(owner) {
  if (owner == null) return
  try {
    localStorage.removeItem(storageKey(owner))
  } catch {
    // 存储不可用时忽略
  }
}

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
      result: obj.result !== undefined ? obj.result : obj
    }
  }
  return { tool: '', result: obj }
}

function isManualPublishOnly(pendingAction, targetScene = scene.value) {
  if (!pendingAction) return false
  const kind =
    pendingAction.actionKind && pendingAction.actionKind !== 'unknown'
      ? pendingAction.actionKind
      : getActionKind(pendingAction, targetScene)
  return kind === 'publish' || (targetScene === 'seller' && kind !== 'cancel')
}

function pendingActionStatusText(pendingAction) {
  if (!pendingAction) return ''
  if (pendingAction.state === 'confirmed') {
    return isManualPublishOnly(pendingAction, scene.value) ? '已确认发布' : '已确认取消'
  }
  return ACTION_LABELS[pendingAction.state] || '该操作已处理'
}

function mapPendingFromHistory(m, targetScene = scene.value) {
  const status = m.pendingActionStatus
  const actionKind = getActionKind(m.pendingAction, targetScene)
  if (status && status !== 'PENDING') {
    return {
      actionId: m.pendingAction?.actionId || '',
      summary: m.pendingAction?.summary || '',
      expiresAt: m.pendingAction?.expiresAt || '',
      actionKind,
      state: status === 'CONFIRMED' ? 'confirmed' : status === 'EXPIRED' ? 'expired' : 'used',
      error: ''
    }
  }
  if (status === 'PENDING' && m.pendingAction?.actionId) {
    return {
      actionId: m.pendingAction.actionId,
      summary:
        m.pendingAction.summary ||
        (actionKind === 'publish' ? '确认发布该商品？' : '确定取消这笔订单吗？'),
      expiresAt: m.pendingAction.expiresAt,
      actionKind,
      state: 'waiting',
      error: ''
    }
  }
  return null
}

function mapHistoryMessages(rawList, targetScene = scene.value) {
  return (rawList || []).map((m) => {
    if (m.role === 'user') {
      return newMessage('user', { id: m.id ?? undefined, text: m.content || '' })
    }
    const draft =
      extractSellerDraft(m.toolResult) ||
      (m.draft || m.productDraft ? extractSellerDraft(m) : null)
    const toolNorm = draft ? null : normalizeToolResult(m.toolResult)
    return newMessage('assistant', {
      id: m.id ?? undefined,
      text: m.content || '',
      citations: Array.isArray(m.citations) ? m.citations : [],
      drafts: draft ? [draft] : [],
      toolResults: toolNorm ? [toolNorm] : [],
      pendingAction: mapPendingFromHistory(m, targetScene)
    })
  })
}

function syncUser() {
  const id = getToken() ? (getUser()?.userId ?? null) : null
  if (id === userId.value) return false
  stopStream()
  sceneStates.support.listSeq++
  sceneStates.support.detailSeq++
  sceneStates.seller.listSeq++
  sceneStates.seller.detailSeq++
  userId.value = id
  scene.value = 'support'
  sceneStates.support = createSceneState(id)
  sceneStates.seller = createSceneState(id)
  creatingSession.value = false
  deletingId.value = ''
  confirming.value = false
  if (id != null) {
    clearLegacyStorage(id)
  } else {
    open.value = false
  }
  return true
}

function openChat(targetScene = 'support') {
  syncUser()
  if (userId.value == null) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  const nextScene = normalizeScene(targetScene)
  if (sending.value && scene.value !== nextScene) {
    open.value = true
    return
  }
  scene.value = nextScene
  open.value = true
  getHealth()
    .then((data) => { mode.value = data?.mode || '' })
    .catch(() => { mode.value = '' })
  const st = sceneStates[nextScene]
  loadSessions(nextScene, {
    autoSelectRecent: !st.loadedInitialSession && !st.sessionId && !st.messages.length
  })
  scrollToBottom(true)
}

function toggleHistory() {
  const st = current.value
  if (st.viewMode === 'history') {
    st.viewMode = 'chat'
    scrollToBottom()
    return
  }
  st.viewMode = 'history'
  if (userId.value != null) loadSessions(scene.value)
}

async function loadSessions(targetScene = scene.value, { autoSelectRecent = false } = {}) {
  if (userId.value == null) return
  const st = sceneStates[targetScene]
  const seq = ++st.listSeq
  st.sessionsLoading = true
  st.sessionsError = ''
  try {
    const list = await listSessions(targetScene)
    if (seq !== st.listSeq || st !== sceneStates[targetScene]) return
    st.sessions = filterSessionsByScene(list, targetScene)
    st.loadedInitialSession = true
    if (autoSelectRecent && st.sessions.length > 0 && !st.sessionId && !st.messages.length) {
      await selectSession(st.sessions[0].id, targetScene)
    }
  } catch (error) {
    if (seq !== st.listSeq || st !== sceneStates[targetScene]) return
    st.sessionsError = error.message || '加载会话列表失败'
  } finally {
    if (seq === st.listSeq && st === sceneStates[targetScene]) st.sessionsLoading = false
  }
}

async function refreshSessionsQuietly(targetScene = scene.value) {
  if (userId.value == null) return
  const st = sceneStates[targetScene]
  const seq = ++st.listSeq
  try {
    const list = await listSessions(targetScene)
    if (seq !== st.listSeq || st !== sceneStates[targetScene]) return
    st.sessions = filterSessionsByScene(list, targetScene)
    st.sessionsError = ''
  } catch {
    // 静默刷新失败不打断当前对话，可在历史面板重试
  }
}

// 流式生成期间禁止切换、新建或删除会话，避免消息流交叉串话；用户可先点击「停止」再切换。
async function selectSession(id, targetScene = scene.value) {
  if (!id || sending.value || userId.value == null) return
  const st = sceneStates[targetScene]
  const seq = ++st.detailSeq
  st.sessionId = id
  st.dialogId = null
  st.messagesError = ''
  st.messagesLoading = true
  st.viewMode = 'chat'
  try {
    const detail = await getSession(id)
    if (seq !== st.detailSeq || st !== sceneStates[targetScene]) return
    st.sessionId = detail?.id || id
    st.messages = mapHistoryMessages(detail?.messages, targetScene)
    if (targetScene === scene.value) scrollToBottom(true)
  } catch (error) {
    if (seq !== st.detailSeq || st !== sceneStates[targetScene]) return
    st.messages = []
    st.messagesError = error.message || '加载会话详情失败'
  } finally {
    if (seq === st.detailSeq && st === sceneStates[targetScene]) st.messagesLoading = false
  }
}

// 新建会话方案：点击「新对话」立即调用 POST /agent-api/api/sessions 创建空会话并切换，保证历史列表与后端一致。
async function newSession() {
  if (sending.value || creatingSession.value || userId.value == null) return
  const targetScene = scene.value
  const st = sceneStates[targetScene]
  creatingSession.value = true
  st.sessionsError = ''
  try {
    const created = await createSession(targetScene)
    if (st !== sceneStates[targetScene]) return
    st.detailSeq++
    st.dialogId = null
    st.messagesError = ''
    st.messagesLoading = false
    st.sessionId = created?.id || null
    st.messages = []
    if (created?.id) {
      st.sessions = [created, ...st.sessions.filter((s) => s.id !== created.id)]
    }
    st.viewMode = 'chat'
    if (targetScene === scene.value) focusInput()
  } catch (error) {
    if (st === sceneStates[targetScene]) {
      st.sessionsError = error.message || '创建新对话失败'
      st.viewMode = 'history'
    }
  } finally {
    creatingSession.value = false
  }
}

async function removeSession(session) {
  if (!session?.id || sending.value || deletingId.value || userId.value == null) return
  if (!window.confirm(`确定删除会话“${sessionTitle(session)}”吗？删除后不可恢复。`)) return
  const targetScene = scene.value
  const st = sceneStates[targetScene]
  deletingId.value = session.id
  st.sessionsError = ''
  try {
    await deleteSession(session.id)
    if (st !== sceneStates[targetScene]) return
    const idx = st.sessions.findIndex((s) => s.id === session.id)
    const nextList = st.sessions.filter((s) => s.id !== session.id)
    st.sessions = nextList
    if (st.sessionId === session.id) {
      st.dialogId = null
      st.messagesError = ''
      const nextSession = nextList[idx] || nextList[idx - 1] || null
      if (nextSession) {
        const seq = ++st.detailSeq
        st.sessionId = nextSession.id
        st.messagesLoading = true
        try {
          const detail = await getSession(nextSession.id)
          if (seq === st.detailSeq && st === sceneStates[targetScene]) {
            st.sessionId = detail?.id || nextSession.id
            st.messages = mapHistoryMessages(detail?.messages, targetScene)
          }
        } catch (err) {
          if (seq === st.detailSeq && st === sceneStates[targetScene]) {
            st.messages = []
            st.messagesError = err.message || '加载会话详情失败'
          }
        } finally {
          if (seq === st.detailSeq && st === sceneStates[targetScene]) st.messagesLoading = false
        }
      } else {
        st.detailSeq++
        st.sessionId = null
        st.messages = []
      }
    }
  } catch (error) {
    if (st === sceneStates[targetScene]) {
      st.sessionsError = error.message || '删除会话失败'
    }
  } finally {
    deletingId.value = ''
  }
}

function newMessage(role, fields = {}) {
  return {
    id: `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 8)}`,
    role,
    text: '',
    status: 'done',
    error: '',
    needLogin: false,
    citations: [],
    drafts: [],
    toolResults: [],
    pendingAction: null,
    ...fields
  }
}

async function send(preset) {
  const targetScene = scene.value
  const st = sceneStates[targetScene]
  const message = (preset ?? st.draft).trim()
  if (!message || sending.value || st.messagesLoading || syncUser() || userId.value == null) return
  if (preset === undefined) st.draft = ''

  st.messages.push(newMessage('user', { text: message }))
  st.messages.push(newMessage('assistant', { status: 'streaming' }))
  const reply = st.messages[st.messages.length - 1]
  scrollToBottom(true)

  const currentCtrl = new AbortController()
  controller = currentCtrl
  sending.value = true
  let completed = false
  const streamState = { gotTool: false }
  try {
    await streamChat({
      message,
      sessionId: st.sessionId,
      scene: targetScene,
      signal: currentCtrl.signal,
      onEvent: (type, data) => {
        if (type === 'done') completed = true
        applyEvent(st, targetScene, reply, type, data, streamState)
      }
    })
    if (completed && st === sceneStates[targetScene]) refreshSessionsQuietly(targetScene)
  } catch (error) {
    if (error.name !== 'AbortError') fail(reply, error.code, error.message)
  } finally {
    if (controller === currentCtrl) {
      controller = null
      sending.value = false
    }
    if (targetScene === scene.value && st === sceneStates[targetScene]) {
      scrollToBottom()
      focusInput()
    }
  }
}

function fail(reply, code, message) {
  reply.status = 'error'
  reply.needLogin = code === 'UNAUTHORIZED'
  reply.error = reply.needLogin ? '登录已失效，请重新登录' : message || '客服暂时无法回复，请稍后再试'
}

function pushDraftUnique(reply, draft) {
  if (!draft) return
  if (!reply.drafts.some((item) => isSameDraft(item, draft))) {
    reply.drafts.push(draft)
  }
}

function applyEvent(targetState, targetScene, reply, type, data, streamState) {
  if (type === 'delta') {
    reply.text += data.text || ''
  } else if (type === 'citations') {
    reply.citations = data.citations || []
  } else if (type === 'tool_result') {
    streamState.gotTool = true
    const draft = extractSellerDraft(data)
    if (draft) {
      pushDraftUnique(reply, draft)
    } else {
      reply.toolResults.push({ tool: data?.tool || '', result: data?.result ?? data })
    }
  } else if (type === 'pending_action') {
    setPending(targetState, targetScene, reply, data)
  } else if (type === 'error') {
    fail(reply, data.error, data.message)
  } else if (type === 'done') {
    if (data.sessionId) targetState.sessionId = data.sessionId
    if (data.reply?.startsWith(reply.text)) reply.text = data.reply
    else if (!reply.text && data.reply) reply.text = data.reply
    if (!reply.citations.length) reply.citations = data.citations || []
    if (!streamState.gotTool && data.toolResult != null) {
      const trDraft = extractSellerDraft(data.toolResult)
      if (trDraft) {
        pushDraftUnique(reply, trDraft)
      } else {
        const t = data.toolResult
        reply.toolResults.push(
          t.result !== undefined ? { tool: t.tool || '', result: t.result } : { tool: '', result: t }
        )
      }
    }
    const doneDraft = extractSellerDraft(data)
    if (doneDraft) pushDraftUnique(reply, doneDraft)
    if (data.pendingAction) setPending(targetState, targetScene, reply, data.pendingAction)
    reply.status = 'done'
  }
  if (targetScene === scene.value && targetState === sceneStates[scene.value]) scrollToBottom()
}

function setPending(targetState, targetScene, reply, action) {
  if (!action?.actionId || reply.pendingAction?.actionId === action.actionId) return
  const actionKind = getActionKind(action, targetScene)
  reply.pendingAction = {
    actionId: action.actionId,
    summary: action.summary || (actionKind === 'publish' ? '确认发布该商品？' : '确定取消这笔订单吗？'),
    expiresAt: action.expiresAt,
    actionKind,
    state: 'waiting',
    error: ''
  }
  if (
    !isManualPublishOnly(reply.pendingAction, targetScene) &&
    targetScene === scene.value &&
    targetState === sceneStates[scene.value]
  ) {
    targetState.dialogId = reply.id
  }
}

function stopStream() {
  if (!controller) return
  controller.abort()
  controller = null
  sending.value = false
  sceneStates.support.messages.forEach((m) => {
    if (m.status === 'streaming') m.status = 'stopped'
  })
  sceneStates.seller.messages.forEach((m) => {
    if (m.status === 'streaming') m.status = 'stopped'
  })
}

async function confirmPending() {
  const message = dialogMessage.value
  const targetScene = scene.value
  const st = sceneStates[targetScene]
  if (!message || confirming.value || syncUser()) return
  if (isManualPublishOnly(message.pendingAction, targetScene)) return
  const action = message.pendingAction

  confirming.value = true
  action.error = ''
  try {
    const result = await confirmAction(action.actionId)
    action.state = 'confirmed'
    st.messages.push(newMessage('assistant', {
      resultTitle: '订单已取消',
      toolResults: [{ tool: 'cancel_order', result }]
    }))
    if (st.dialogId === message.id) st.dialogId = null
    refreshSessionsQuietly(targetScene)
  } catch (error) {
    if (error.code === 'ACTION_ALREADY_USED') {
      action.state = 'used'
      action.error = '该操作已经执行过，请勿重复确认，可到订单列表核对状态。'
    } else if (error.code === 'ACTION_EXPIRED') {
      action.state = 'expired'
      action.error = '确认已过期，请重新发起取消。'
    } else {
      action.error = error.message
    }
  } finally {
    confirming.value = false
    if (targetScene === scene.value && st === sceneStates[targetScene]) {
      scrollToBottom(true)
    }
  }
}

function applySellerDraft(draft) {
  if (!draft) return
  window.dispatchEvent(new CustomEvent(SELLER_DRAFT_EVENT, { detail: { ...draft } }))
  open.value = false
}

function handleOpenSellerAssistant() {
  openChat('seller')
}

function onEnter(event) {
  if (event.shiftKey || event.isComposing || event.keyCode === 229) return
  event.preventDefault()
  send()
}

function onEscape(event) {
  if (!event.isComposing) open.value = false
}

function onScroll() {
  const el = listEl.value
  if (!el) return
  if (el.scrollHeight - el.scrollTop - el.clientHeight < 40) stickToBottom = true
  else if (el.scrollTop < lastScrollTop) stickToBottom = false
  lastScrollTop = el.scrollTop
}

async function scrollToBottom(force = false) {
  if (force) stickToBottom = true
  await nextTick()
  if (stickToBottom && listEl.value) listEl.value.scrollTop = listEl.value.scrollHeight
}

async function focusInput() {
  await nextTick()
  if (
    !current.value.dialogId &&
    current.value.viewMode === 'chat' &&
    window.matchMedia('(min-width: 641px)').matches
  ) {
    inputEl.value?.focus()
  }
}

watch(() => route.fullPath, syncUser)
watch(open, (value) => {
  clearInterval(authTimer)
  if (value) authTimer = setInterval(syncUser, 1000)
})
onMounted(() => {
  window.addEventListener('storage', syncUser)
  window.addEventListener(OPEN_SELLER_ASSISTANT_EVENT, handleOpenSellerAssistant)
})
onBeforeUnmount(() => {
  window.removeEventListener('storage', syncUser)
  window.removeEventListener(OPEN_SELLER_ASSISTANT_EVENT, handleOpenSellerAssistant)
  clearInterval(authTimer)
  sceneStates.support.listSeq++
  sceneStates.support.detailSeq++
  sceneStates.seller.listSeq++
  sceneStates.seller.detailSeq++
  controller?.abort()
})

syncUser()
</script>

<style scoped>
.sc-fab {
  position: fixed;
  right: 20px;
  bottom: calc(20px + env(safe-area-inset-bottom, 0px));
  z-index: 190;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 12px 18px;
  border: 0;
  border-radius: 999px;
  background: var(--primary);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  box-shadow: var(--shadow);
  cursor: pointer;
}
.sc-fab:hover { background: var(--primary-hover); }

.sc-panel {
  position: fixed;
  right: 20px;
  bottom: 20px;
  z-index: 200;
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
  width: 400px;
  height: 600px;
  max-width: calc(100vw - 40px);
  max-height: calc(100vh - 96px);
  overflow: hidden;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--surface);
  color: var(--text);
  box-shadow: var(--shadow);
}

.sc-header {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 14px;
  border-bottom: 1px solid var(--border);
}
.sc-header h2 { margin: 0; font-size: 16px; }
.sc-badge {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--warning-soft);
  color: var(--warning);
  font-size: 12px;
}
.sc-history-btn { margin-left: auto; }
.sc-close {
  display: inline-flex;
  padding: 4px;
  border: 0;
  background: none;
  color: var(--text-secondary);
  cursor: pointer;
}
.sc-text-btn {
  padding: 2px 4px;
  border: 0;
  background: none;
  color: var(--primary);
  font-size: 13px;
  cursor: pointer;
}

.sc-history {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 12px;
  background: var(--surface-muted);
}
.sc-history-tip {
  margin: 0;
  padding: 8px 10px;
  border-radius: var(--radius);
  background: var(--warning-soft);
  color: var(--warning);
  font-size: 12px;
}
.sc-history-error {
  margin: auto;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 12px;
  color: var(--danger);
  font-size: 13px;
  text-align: center;
}
.sc-session-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.sc-session-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 6px 4px 4px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--surface);
}
.sc-session-item.active {
  border-color: var(--primary);
  background: var(--primary-soft);
}
.sc-session-item.disabled { opacity: 0.7; }
.sc-session-pick {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 6px 8px;
  border: 0;
  background: transparent;
  color: var(--text);
  text-align: left;
  cursor: pointer;
}
.sc-session-pick:disabled { cursor: not-allowed; }
.sc-session-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
  font-weight: 500;
}
.sc-session-meta {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
  color: var(--text-secondary);
}
.sc-session-del {
  flex-shrink: 0;
  padding: 4px 8px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--text-secondary);
  font-size: 12px;
  cursor: pointer;
}
.sc-session-del:hover:not(:disabled) {
  color: var(--danger);
  background: var(--danger-soft);
}

.sc-list {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 14px;
  background: var(--surface-muted);
}
.sc-empty { margin: auto; max-width: 260px; text-align: center; color: var(--text-secondary); font-size: 14px; }
.sc-row { display: flex; flex-shrink: 0; }
.sc-row.user { justify-content: flex-end; }
.sc-msg { display: flex; flex-direction: column; gap: 6px; min-width: 0; max-width: 85%; }
.sc-bubble {
  margin: 0;
  padding: 9px 12px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--surface);
  font-size: 14px;
  line-height: 1.6;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.user .sc-bubble { border-color: var(--primary); background: var(--primary); color: #fff; }
.sc-note { margin: 0; color: var(--text-secondary); font-size: 13px; }
.sc-manual-tip {
  margin: 0;
  padding: 7px 10px;
  border-radius: var(--radius);
  background: var(--warning-soft);
  color: var(--warning);
  font-size: 12px;
  line-height: 1.5;
}
.sc-generating { animation: sc-pulse 1.4s ease-in-out infinite; }
@keyframes sc-pulse { 50% { opacity: 0.4; } }
.sc-error {
  padding: 8px 10px;
  border-radius: var(--radius);
  background: var(--danger-soft);
  color: var(--danger);
  font-size: 13px;
}

.sc-composer {
  padding: 10px 12px calc(10px + env(safe-area-inset-bottom, 0px));
  border-top: 1px solid var(--border);
}
.sc-chips { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 8px; }
.sc-chip {
  padding: 4px 10px;
  border: 1px solid var(--border);
  border-radius: 999px;
  background: var(--primary-soft);
  color: var(--primary);
  font-size: 12px;
  cursor: pointer;
}
.sc-input { display: flex; align-items: flex-end; gap: 8px; }
.sc-input textarea {
  flex: 1;
  min-width: 0;
  box-sizing: border-box;
  resize: none;
  padding: 8px 10px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--surface);
  color: var(--text);
  font: inherit;
  font-size: 14px;
}
.sc-send,
.sc-stop {
  padding: 9px 16px;
  border: 1px solid var(--primary);
  border-radius: var(--radius);
  background: var(--primary);
  color: #fff;
  cursor: pointer;
}
.sc-stop { background: var(--surface); color: var(--primary); }

button:disabled { opacity: 0.5; cursor: not-allowed; }
button:focus-visible,
textarea:focus-visible { outline: 2px solid var(--primary); outline-offset: 2px; }

@media (max-width: 640px) {
  .sc-panel {
    inset: 0;
    width: auto;
    height: auto;
    max-width: none;
    max-height: none;
    border: 0;
    border-radius: 0;
  }
  .sc-header { padding-top: calc(12px + env(safe-area-inset-top, 0px)); }
  .sc-input textarea { font-size: 16px; }
}
@media (prefers-reduced-motion: reduce) {
  .sc-generating { animation: none; }
}
</style>
