<script setup>
import { computed, onUnmounted, ref } from 'vue'
import { confirmAction } from '../api/chat'
import { getActionKind } from '../utils/sellerDraft'

const props = defineProps({
  action: { type: Object, required: true },
  scene: { type: String, default: '' },
})
const emit = defineEmits(['confirmed', 'close', 'status'])

const COPY_BY_KIND = {
  publish: {
    title: '确认发布商品',
    defaultSummary: '确认发布该商品？',
    cancelLabel: '暂不发布',
    confirmLabel: '确认发布',
    busyLabel: '发布中…',
    alreadyUsed: '该操作已经执行过，请勿重复确认。',
    expired: '确认已过期，请重新发起发布请求。',
  },
  cancel: {
    title: '请确认操作',
    defaultSummary: '确认取消该订单？',
    cancelLabel: '暂不取消',
    confirmLabel: '确认取消订单',
    busyLabel: '处理中…',
    alreadyUsed: '该操作已经执行过，请勿重复确认。可查询订单核对状态。',
    expired: '确认已过期，请重新发起取消请求。',
  },
  unknown: {
    title: '请确认操作',
    defaultSummary: '确认执行该操作？',
    cancelLabel: '暂不执行',
    confirmLabel: '确认执行',
    busyLabel: '处理中…',
    alreadyUsed: '该操作已经执行过，请勿重复确认。',
    expired: '确认已过期，请重新发起请求。',
  },
}

const copy = computed(() => COPY_BY_KIND[getActionKind(props.action, props.scene)] || COPY_BY_KIND.unknown)
const errorMap = computed(() => ({
  ACTION_ALREADY_USED: copy.value.alreadyUsed,
  ACTION_EXPIRED: copy.value.expired,
}))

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
    dead.value = e.code in errorMap.value
    error.value = errorMap.value[e.code] || e.message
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
      <h2 id="confirm-title">{{ copy.title }}</h2>
      <p class="summary">{{ action.summary || copy.defaultSummary }}</p>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-if="!dead && expired" class="error">{{ copy.expired }}</p>
      <p v-else-if="!dead && seconds !== null" class="time">
        剩余确认时间 {{ Math.floor(seconds / 60) }} 分 {{ seconds % 60 }} 秒
      </p>
      <div class="row">
        <button class="btn" :disabled="busy" @click="emit('close')">{{ copy.cancelLabel }}</button>
        <button class="btn primary" :disabled="busy || expired || dead" @click="submit">
          {{ busy ? copy.busyLabel : copy.confirmLabel }}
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
