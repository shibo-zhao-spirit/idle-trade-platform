<script setup>
import { nextTick, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { getHealth, streamChat } from '../api/chat'
import { logout } from '../api/auth'
import { ApiError, getUsername } from '../api/http'
import CitationList from '../components/CitationList.vue'
import ConfirmActionDialog from '../components/ConfirmActionDialog.vue'
import ToolResultCard from '../components/ToolResultCard.vue'

const router = useRouter()
const username = getUsername()
const storageKey = `itsa_chat_${username}`
const chips = ['超时多久自动关单？', '查一下我的订单', '信用分低于 60 会怎样？', '帮我取消待支付订单']
const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 8)

function load() {
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey))
    return {
      sessionId: saved?.sessionId || '',
      messages: (saved?.messages || []).map((m) =>
        m.streaming ? { ...m, streaming: false, error: '生成已中断，请重新发送' } : m,
      ),
    }
  } catch {
    return { sessionId: '', messages: [] }
  }
}

const initial = load()
const messages = ref(initial.messages)
const sessionId = ref(initial.sessionId)
const input = ref('')
const sending = ref(false)
const pending = ref(null)
const mock = ref(false)
const listEl = ref(null)
let controller = null

const scrollToBottom = () =>
  nextTick(() => {
    if (listEl.value) listEl.value.scrollTop = listEl.value.scrollHeight
  })

watch(
  [messages, sessionId],
  () => {
    const el = listEl.value
    if (el && el.scrollHeight - el.scrollTop - el.clientHeight < 80) scrollToBottom()
    try {
      localStorage.setItem(storageKey, JSON.stringify({ sessionId: sessionId.value, messages: messages.value }))
    } catch {}
  },
  { deep: true },
)

onMounted(() => {
  scrollToBottom()
  getHealth().then((health) => (mock.value = health?.mode === 'mock')).catch(() => {})
})
onUnmounted(() => controller?.abort())

function addTool(bot, tool, result) {
  const index = messages.value.indexOf(bot)
  messages.value.splice(bot.text ? index + 1 : index, 0, { id: uid(), role: 'tool', tool, result })
}

async function send(preset) {
  const text = (preset ?? input.value).trim()
  if (!text || sending.value) return
  if (preset === undefined) input.value = ''
  sending.value = true
  const ctrl = (controller = new AbortController())
  const bot = reactive({ id: uid(), role: 'assistant', text: '', citations: [], error: '', streaming: true })
  messages.value.push({ id: uid(), role: 'user', text }, bot)
  scrollToBottom()
  let gotTool = false
  let gotPending = false
  const onEvent = (event, data) => {
    if (ctrl.signal.aborted) return
    if (event === 'delta') bot.text += data?.text || ''
    else if (event === 'citations') bot.citations = data?.citations || []
    else if (event === 'tool_result') { gotTool = true; addTool(bot, data?.tool || '', data?.result ?? data) }
    else if (event === 'pending_action' && data?.actionId) { gotPending = true; pending.value = data }
    else if (event === 'done') {
      if (data?.sessionId) sessionId.value = data.sessionId
      if (!bot.text) bot.text = data?.reply || ''
      if (!bot.citations.length) bot.citations = data?.citations || []
      if (!gotTool && data?.toolResult != null) addTool(bot, data.toolResult.tool || '', data.toolResult.result ?? data.toolResult)
      if (!gotPending && data?.pendingAction?.actionId) pending.value = data.pendingAction
    } else if (event === 'error') {
      bot.error = data?.message || data?.error || '生成回复失败'
      if (data?.error === 'UNAUTHORIZED') { window.alert('登录已过期，请重新登录'); exit() }
    }
  }
  try {
    await streamChat({ sessionId: sessionId.value, message: text, signal: ctrl.signal }, onEvent)
  } catch (e) {
    if (e.name !== 'AbortError') {
      bot.error = e instanceof ApiError ? e.message : '网络异常，回复可能不完整'
      if (e.code === 'UNAUTHORIZED') window.alert(e.message)
    }
  } finally {
    bot.streaming = false
    const index = messages.value.indexOf(bot)
    if (index >= 0 && !bot.text && !bot.error && !bot.citations.length) messages.value.splice(index, 1)
    if (controller === ctrl) sending.value = false
  }
}

function onKeydown(e) {
  if (e.key !== 'Enter' || e.shiftKey || e.isComposing || e.keyCode === 229) return
  e.preventDefault()
  send()
}

function onConfirmed(result) {
  messages.value.push({ id: uid(), role: 'tool', tool: 'cancel_order', result, done: true })
  pending.value = null
  scrollToBottom()
}

function newChat() {
  controller?.abort(); controller = null; sending.value = false; pending.value = null
  sessionId.value = ''; messages.value = []
}

function exit() {
  controller?.abort(); logout(); router.replace('/login')
}
</script>

<template>
  <div class="chat">
    <header>
      <strong class="brand">旧物新主 · 智能客服</strong>
      <span v-if="mock" class="badge">演示模式</span>
      <span class="who">{{ username }}</span>
      <button class="btn" @click="newChat">新会话</button>
      <button class="btn" @click="exit">退出登录</button>
    </header>
    <main ref="listEl" class="list">
      <div v-if="!messages.length" class="card welcome">
        <h2>你好，我是旧物新主智能客服</h2>
        <p>我可以查订单、查商品、解答平台规则，也能帮你取消待支付订单（执行前需要你确认）。</p>
      </div>
      <div v-for="m in messages" :key="m.id" :class="['msg', m.role]">
        <ToolResultCard v-if="m.role === 'tool'" class="side" :tool="m.tool" :result="m.result" :done="m.done" />
        <template v-else>
          <div class="card bubble">
            <span class="text">{{ m.text }}</span>
            <div v-if="m.streaming" class="loading" role="status"><i></i>生成中…</div>
            <p v-if="m.error" class="error" role="alert">{{ m.error }}</p>
          </div>
          <CitationList v-if="m.citations?.length" class="side" :citations="m.citations" />
        </template>
      </div>
    </main>
    <footer>
      <div class="chips">
        <button v-for="c in chips" :key="c" class="chip" :disabled="sending" @click="send(c)">{{ c }}</button>
      </div>
      <div class="composer">
        <textarea v-model="input" rows="2" placeholder="输入问题，Enter 发送，Shift+Enter 换行" aria-label="输入问题" @keydown="onKeydown"></textarea>
        <button class="btn primary" :disabled="sending || !input.trim()" @click="send()">发送</button>
      </div>
    </footer>
    <ConfirmActionDialog v-if="pending" :key="pending.actionId" :action="pending" @confirmed="onConfirmed" @close="pending = null" />
  </div>
</template>

<style scoped>
.chat { display: flex; flex-direction: column; height: 100%; height: 100dvh; max-width: 820px; margin: 0 auto; }
header { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; padding: 10px 12px; background: #fff; border-bottom: 1px solid var(--border); }
.brand { margin-right: auto; }
.badge { padding: 0 8px; font-size: 12px; color: #92400e; background: #fef3c7; border-radius: var(--radius); }
.who { color: var(--muted); }
.list { flex: 1; min-height: 0; overflow-y: auto; padding: 16px 12px; }
.welcome h2 { margin: 0; font-size: 18px; }
.welcome p { margin: 8px 0 0; color: var(--muted); }
.msg { display: flex; flex-direction: column; align-items: flex-start; margin-bottom: 12px; }
.msg.user { align-items: flex-end; }
.bubble { max-width: 85%; overflow-wrap: anywhere; }
.user .bubble { background: var(--primary); border-color: var(--primary); color: #fff; }
.text { white-space: pre-wrap; }
.side { width: 85%; }
.loading { display: flex; align-items: center; gap: 6px; color: var(--muted); font-size: 13px; }
.loading i { width: 12px; height: 12px; border: 2px solid var(--border); border-top-color: var(--primary); border-radius: 50%; animation: spin 0.8s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }
footer { padding: 8px 12px calc(12px + env(safe-area-inset-bottom)); }
.chips { display: flex; gap: 8px; overflow-x: auto; padding-bottom: 8px; }
.composer { display: flex; align-items: flex-end; gap: 8px; }
.composer textarea { flex: 1; resize: none; }
</style>
