<template>
  <template v-if="!hiddenRoute">
    <button v-if="!open" type="button" class="sc-fab" @click="openChat">
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
           stroke-width="2" stroke-linejoin="round" aria-hidden="true">
        <path d="M4 5h16v11H9l-5 4z" />
      </svg>
      智能客服
    </button>

    <section v-else class="sc-panel" role="dialog" aria-label="智能客服" @keydown.esc="onEscape">
      <header class="sc-header">
        <h2>智能客服</h2>
        <span v-if="mode === 'mock'" class="sc-badge">演示模式</span>
        <button type="button" class="sc-text-btn sc-new" @click="newSession">新会话</button>
        <button type="button" class="sc-close" aria-label="关闭" @click="open = false">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" aria-hidden="true">
            <path d="M6 6l12 12M18 6L6 18" />
          </svg>
        </button>
      </header>

      <div ref="listEl" class="sc-list" @scroll.passive="onScroll">
        <p v-if="!chat.messages.length" class="sc-empty">
          可以问我交易规则、查订单和商品，或取消待支付订单。
        </p>

        <div v-for="m in chat.messages" :key="m.id" class="sc-row" :class="m.role">
          <div class="sc-msg">
            <p v-if="m.text" class="sc-bubble">{{ m.text }}</p>
            <ToolResultCard
              v-for="(item, index) in m.toolResults"
              :key="index"
              :tool="item.tool"
              :result="item.result"
              :title="m.resultTitle"
            />
            <CitationList v-if="m.citations.length" :citations="m.citations" />

            <div v-if="m.pendingAction" class="sc-note">
              <button v-if="m.pendingAction.state === 'waiting'" type="button"
                      class="sc-text-btn" @click="dialogId = m.id">
                查看待确认的取消操作
              </button>
              <span v-else>{{ ACTION_LABELS[m.pendingAction.state] }}</span>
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
      </div>

      <div class="sc-composer">
        <div class="sc-chips">
          <button v-for="q in QUICK_QUESTIONS" :key="q" type="button" class="sc-chip"
                  :disabled="sending" @click="send(q)">
            {{ q }}
          </button>
        </div>
        <div class="sc-input">
          <textarea
            ref="inputEl"
            v-model="draft"
            rows="2"
            aria-label="输入问题"
            placeholder="Enter 发送，Shift+Enter 换行"
            :disabled="sending"
            @keydown.enter="onEnter"
          ></textarea>
          <button v-if="sending" type="button" class="sc-stop" @click="stopStream">停止</button>
          <button v-else type="button" class="sc-send" :disabled="!draft.trim()" @click="send()">发送</button>
        </div>
      </div>
    </section>

    <ConfirmActionDialog
      v-if="open && dialogMessage"
      :key="dialogMessage.id"
      :action="dialogMessage.pendingAction"
      :busy="confirming"
      @confirm="confirmPending"
      @close="dialogId = null"
    />
  </template>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { confirmAction, getHealth, handleUnauthorized, streamChat } from '../api/agent'
import { getToken, getUser } from '../utils/storage'
import CitationList from './support/CitationList.vue'
import ToolResultCard from './support/ToolResultCard.vue'
import ConfirmActionDialog from './support/ConfirmActionDialog.vue'

const QUICK_QUESTIONS = ['超时多久自动关单？', '查一下我的订单', '信用分低于 60 会怎样？', '帮我取消待支付订单']
const ACTION_LABELS = { confirmed: '已确认取消', expired: '确认已过期，请重新发起', used: '该操作已执行过' }
const MAX_SAVED = 100

const route = useRoute()
const router = useRouter()

const open = ref(false)
const userId = ref(null)
const chat = ref(emptyChat(null))
const draft = ref('')
const sending = ref(false)
const mode = ref('')
const dialogId = ref(null)
const confirming = ref(false)
const listEl = ref(null)
const inputEl = ref(null)

let controller = null
let authTimer = 0
let stickToBottom = true
let lastScrollTop = 0

const hiddenRoute = computed(() => ['/login', '/register'].includes(route.path))
const dialogMessage = computed(() =>
  chat.value.messages.find((m) => m.id === dialogId.value && m.pendingAction)
)

function emptyChat(owner) {
  return { owner, sessionId: null, messages: [] }
}

function storageKey(owner) {
  return `campus_trade_agent_chat_${owner}`
}

function loadChat(owner) {
  if (owner == null) return emptyChat(null)
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey(owner)))
    if (Array.isArray(saved?.messages)) {
      const messages = saved.messages.map((m) =>
        m.status === 'streaming' ? { ...m, status: 'error', error: '上次回复被中断，请重新提问' } : m
      )
      return { owner, sessionId: saved.sessionId || null, messages }
    }
  } catch {
    // 记录损坏或存储不可用：从空会话开始
  }
  return emptyChat(owner)
}

function save(target) {
  if (target.owner == null) return
  try {
    localStorage.setItem(storageKey(target.owner), JSON.stringify({
      sessionId: target.sessionId,
      messages: target.messages.slice(-MAX_SAVED)
    }))
  } catch {
    // 存储已满或被禁用：仅保留内存中的会话
  }
}

function syncUser() {
  const id = getToken() ? (getUser()?.userId ?? null) : null
  if (id === userId.value) return false
  stopStream()
  dialogId.value = null
  draft.value = ''
  userId.value = id
  chat.value = loadChat(id)
  if (id == null) open.value = false
  return true
}

function openChat() {
  syncUser()
  if (userId.value == null) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  open.value = true
  getHealth()
    .then((data) => { mode.value = data?.mode || '' })
    .catch(() => { mode.value = '' })
  scrollToBottom(true)
}

function newSession() {
  stopStream()
  dialogId.value = null
  chat.value = emptyChat(userId.value)
  save(chat.value)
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
    toolResults: [],
    pendingAction: null,
    ...fields
  }
}

async function send(preset) {
  const message = (preset ?? draft.value).trim()
  if (!message || sending.value || syncUser() || userId.value == null) return
  if (preset === undefined) draft.value = ''

  const target = chat.value
  target.messages.push(newMessage('user', { text: message }))
  target.messages.push(newMessage('assistant', { status: 'streaming' }))
  const reply = target.messages[target.messages.length - 1]
  save(target)
  scrollToBottom(true)

  const current = new AbortController()
  controller = current
  sending.value = true
  try {
    await streamChat({
      message,
      sessionId: target.sessionId,
      signal: current.signal,
      onEvent: (type, data) => applyEvent(target, reply, type, data)
    })
  } catch (error) {
    if (error.name !== 'AbortError') fail(reply, error.code, error.message)
  } finally {
    if (controller === current) {
      controller = null
      sending.value = false
    }
    if (target === chat.value) {
      save(target)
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

function applyEvent(target, reply, type, data) {
  if (type === 'delta') {
    reply.text += data.text || ''
  } else if (type === 'citations') {
    reply.citations = data.citations || []
  } else if (type === 'tool_result') {
    reply.toolResults.push({ tool: data.tool, result: data.result })
  } else if (type === 'pending_action') {
    setPending(target, reply, data)
  } else if (type === 'error') {
    fail(reply, data.error, data.message)
  } else if (type === 'done') {
    if (data.sessionId) target.sessionId = data.sessionId
    if (data.reply?.startsWith(reply.text)) reply.text = data.reply
    if (!reply.citations.length) reply.citations = data.citations || []
    if (!reply.toolResults.length && data.toolResult) {
      const t = data.toolResult
      reply.toolResults.push(t.result !== undefined ? { tool: t.tool, result: t.result } : { result: t })
    }
    if (data.pendingAction) setPending(target, reply, data.pendingAction)
    reply.status = 'done'
  }
  if (target === chat.value) scrollToBottom()
}

function setPending(target, reply, action) {
  if (!action.actionId || reply.pendingAction?.actionId === action.actionId) return
  reply.pendingAction = {
    actionId: action.actionId,
    summary: action.summary || '确定取消这笔订单吗？',
    expiresAt: action.expiresAt,
    state: 'waiting',
    error: ''
  }
  if (target === chat.value) {
    dialogId.value = reply.id
    save(target)
  }
}

function stopStream() {
  if (!controller) return
  controller.abort()
  controller = null
  sending.value = false
  chat.value.messages.forEach((m) => {
    if (m.status === 'streaming') m.status = 'stopped'
  })
  save(chat.value)
}

async function confirmPending() {
  const message = dialogMessage.value
  if (!message || confirming.value || syncUser()) return
  const target = chat.value
  const action = message.pendingAction

  confirming.value = true
  action.error = ''
  try {
    const result = await confirmAction(action.actionId)
    action.state = 'confirmed'
    target.messages.push(newMessage('assistant', {
      resultTitle: '订单已取消',
      toolResults: [{ tool: 'cancel_order', result }]
    }))
    if (dialogId.value === message.id) dialogId.value = null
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
    if (target === chat.value) {
      save(target)
      scrollToBottom(true)
    }
  }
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
  if (!dialogId.value && window.matchMedia('(min-width: 641px)').matches) inputEl.value?.focus()
}

watch(() => route.fullPath, syncUser)
watch(open, (value) => {
  clearInterval(authTimer)
  if (value) authTimer = setInterval(syncUser, 1000)
})
onMounted(() => window.addEventListener('storage', syncUser))
onBeforeUnmount(() => {
  window.removeEventListener('storage', syncUser)
  clearInterval(authTimer)
  controller?.abort()
})

syncUser()
</script>

<style scoped>
.sc-fab {
  position: fixed;
  right: 20px;
  bottom: calc(20px + env(safe-area-inset-bottom, 0px));
  z-index: 50;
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
  z-index: 60;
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
.sc-new { margin-left: auto; }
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
