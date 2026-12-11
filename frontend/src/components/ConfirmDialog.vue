<template>
  <Teleport to="body">
    <div
      v-if="open"
      class="confirm-backdrop"
      role="presentation"
      @click.self="emit('cancel')"
    >
      <div
        class="confirm-dialog card"
        role="alertdialog"
        aria-modal="true"
        :aria-labelledby="titleId"
        :aria-describedby="descId"
      >
        <h2 :id="titleId" class="confirm-title">{{ title }}</h2>
        <p :id="descId" class="confirm-message">{{ message }}</p>
        <div class="confirm-actions">
          <button
            ref="cancelBtnRef"
            type="button"
            class="btn btn-outline"
            :disabled="busy"
            @click="emit('cancel')"
          >
            {{ cancelText }}
          </button>
          <button
            type="button"
            class="btn"
            :class="confirmVariantClass"
            :disabled="busy"
            @click="emit('confirm')"
          >
            {{ busy ? busyText : confirmText }}
          </button>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'

const props = defineProps({
  open: {
    type: Boolean,
    default: false
  },
  title: {
    type: String,
    default: '请确认操作'
  },
  message: {
    type: String,
    default: ''
  },
  confirmText: {
    type: String,
    default: '确认'
  },
  cancelText: {
    type: String,
    default: '取消'
  },
  busyText: {
    type: String,
    default: '处理中...'
  },
  variant: {
    type: String,
    default: 'danger'
  },
  busy: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['confirm', 'cancel'])

const cancelBtnRef = ref(null)
const uid = Math.random().toString(36).slice(2, 8)
const titleId = `confirm-title-${uid}`
const descId = `confirm-desc-${uid}`

const confirmVariantClass = computed(() => {
  if (props.variant === 'primary') return 'btn-primary'
  if (props.variant === 'success') return 'btn-success'
  if (props.variant === 'warning') return 'btn-warning'
  return 'btn-danger'
})

function handleKeydown(event) {
  if (event.key === 'Escape' && props.open && !props.busy) {
    emit('cancel')
  }
}

watch(
  () => props.open,
  async (isOpen) => {
    if (isOpen) {
      window.addEventListener('keydown', handleKeydown)
      await nextTick()
      cancelBtnRef.value?.focus()
    } else {
      window.removeEventListener('keydown', handleKeydown)
    }
  }
)

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
})
</script>
