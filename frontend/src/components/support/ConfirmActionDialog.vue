<template>
  <div class="overlay" @keydown.esc="close">
    <div class="dialog" role="alertdialog" aria-modal="true"
         aria-labelledby="sc-confirm-title" aria-describedby="sc-confirm-summary">
      <h3 id="sc-confirm-title">确认取消订单</h3>
      <p id="sc-confirm-summary" class="summary">{{ action.summary }}</p>
      <p v-if="!blocked && remaining !== null" class="countdown">请在 {{ clock }} 内确认</p>
      <p v-if="notice" class="notice" role="alert">{{ notice }}</p>
      <div class="actions">
        <button ref="closeButton" type="button" :disabled="busy" @click="close">
          {{ blocked ? '关闭' : '暂不取消' }}
        </button>
        <button type="button" class="danger" :disabled="busy || blocked" @click="$emit('confirm')">
          {{ busy ? '正在取消…' : '确认取消订单' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

const props = defineProps({
  action: { type: Object, required: true },
  busy: { type: Boolean, default: false }
})
const emit = defineEmits(['confirm', 'close'])

const closeButton = ref(null)
const now = ref(Date.now())
let timer = 0

const remaining = computed(() => {
  const end = Date.parse(props.action.expiresAt)
  return Number.isNaN(end) ? null : Math.max(0, Math.ceil((end - now.value) / 1000))
})
const blocked = computed(() => props.action.state !== 'waiting' || remaining.value === 0)
const clock = computed(
  () => `${Math.floor(remaining.value / 60)}:${String(remaining.value % 60).padStart(2, '0')}`
)
const notice = computed(() => {
  if (props.action.error) return props.action.error
  return remaining.value === 0 ? '确认已过期，请重新发起取消。' : ''
})

function close() {
  if (!props.busy) emit('close')
}

onMounted(() => {
  timer = setInterval(() => { now.value = Date.now() }, 500)
  closeButton.value?.focus()
})
onBeforeUnmount(() => clearInterval(timer))
</script>

<style scoped>
.overlay {
  position: fixed;
  inset: 0;
  z-index: 300;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  background: rgba(15, 23, 42, 0.45);
}
.dialog {
  box-sizing: border-box;
  width: 100%;
  max-width: 340px;
  padding: 20px;
  border-radius: var(--radius);
  background: var(--surface);
  color: var(--text);
  box-shadow: var(--shadow);
}
h3 { margin: 0 0 10px; font-size: 16px; }
.summary { white-space: pre-wrap; overflow-wrap: anywhere; font-size: 14px; }
.countdown { color: var(--warning); font-size: 13px; }
.notice {
  padding: 8px 10px;
  border-radius: var(--radius);
  background: var(--danger-soft);
  color: var(--danger);
  font-size: 13px;
}
.actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; }
button {
  padding: 8px 14px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--surface);
  color: var(--text);
  cursor: pointer;
}
button.danger { border-color: var(--danger); background: var(--danger); color: #fff; }
button:disabled { opacity: 0.5; cursor: not-allowed; }
button:focus-visible { outline: 2px solid var(--primary); outline-offset: 2px; }
</style>
