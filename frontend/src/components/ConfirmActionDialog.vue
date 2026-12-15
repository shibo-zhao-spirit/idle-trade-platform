<script setup>
import { computed, onUnmounted, ref } from 'vue'
import { confirmAction } from '../api/chat'

const props = defineProps({ action: { type: Object, required: true } })
const emit = defineEmits(['confirmed', 'close', 'status'])

const ERRORS = {
  ACTION_ALREADY_USED: '该操作已经执行过，请勿重复确认。可查询订单核对状态。',
  ACTION_EXPIRED: '确认已过期，请重新发起取消请求。',
}

function parseTime(value) {
  const text = String(value)
  if (/^\d+$/.test(text)) return Number(text) * (Number(text) < 1e12 ? 1000 : 1)
  return Date.parse(text.replace(/(\.\d{3})\d+/, '$1'))
}

const expiresAt = parseTime(props.action.expiresAt)
const now = ref(Date.now())
const timer = setInterval(() => (now.value = Date.now()), 1000)
onUnmounted(() => clearInterval(timer))

const seconds = computed(() =>
  Number.isNaN(expiresAt) ? null : Math.max(0, Math.ceil((expiresAt - now.value) / 1000)),
)
const expired = computed(() => seconds.value === 0)
const busy = ref(false)
const dead = ref(false)
const error = ref('')

async function submit() {
  busy.value = true
  error.value = ''
  try {
    emit('confirmed', await confirmAction(props.action.actionId))
  } catch (e) {
    dead.value = e.code in ERRORS
    error.value = ERRORS[e.code] || e.message
    if (e.code === 'ACTION_ALREADY_USED') emit('status', 'CONFIRMED')
    else if (e.code === 'ACTION_EXPIRED') emit('status', 'EXPIRED')
    if (e.code === 'UNAUTHORIZED') window.alert(e.message)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="mask">
    <div class="card dialog" role="dialog" aria-modal="true" aria-labelledby="confirm-title">
      <h2 id="confirm-title">请确认操作</h2>
      <p class="summary">{{ action.summary || '确认取消该订单？' }}</p>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-if="!dead && expired" class="error">确认已过期，请重新发起取消请求。</p>
      <p v-else-if="!dead && seconds !== null" class="time">
        剩余确认时间 {{ Math.floor(seconds / 60) }} 分 {{ seconds % 60 }} 秒
      </p>
      <div class="row">
        <button class="btn" :disabled="busy" @click="emit('close')">暂不取消</button>
        <button class="btn primary" :disabled="busy || expired || dead" @click="submit">
          {{ busy ? '处理中…' : '确认取消订单' }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.mask { position: fixed; inset: 0; z-index: 10; display: flex; align-items: center; justify-content: center; padding: 16px; background: rgb(17 24 39 / 45%); }
.dialog { width: 100%; max-width: 380px; max-height: 100%; overflow-y: auto; padding: 20px; }
h2 { margin: 0; font-size: 18px; }
.summary { white-space: pre-wrap; overflow-wrap: anywhere; }
.time { color: var(--muted); font-size: 13px; }
.row { justify-content: flex-end; margin-top: 16px; }
</style>
