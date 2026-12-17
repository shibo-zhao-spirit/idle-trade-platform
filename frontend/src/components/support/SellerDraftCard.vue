<template>
  <section class="draft-card" :aria-label="cardTitle">
    <div class="draft-head">
      <p class="heading">{{ cardTitle }}</p>
      <span class="draft-badge">卖家助手生成</span>
    </div>

    <dl class="draft-fields">
      <template v-if="draft?.title">
        <dt>标题</dt>
        <dd class="draft-title">{{ draft.title }}</dd>
      </template>
      <template v-if="formattedPrice">
        <dt>建议价</dt>
        <dd class="draft-price">{{ formattedPrice }}</dd>
      </template>
      <template v-if="draft?.description">
        <dt>描述</dt>
        <dd class="draft-desc">{{ draft.description }}</dd>
      </template>
    </dl>

    <p v-if="sampleSummary" class="draft-meta">{{ sampleSummary }}</p>
    <p v-if="draft?.priceNote" class="draft-meta">{{ draft.priceNote }}</p>

    <div class="draft-actions">
      <button type="button" class="draft-apply-btn" @click="$emit('apply', draft)">
        填入发布表单
      </button>
    </div>
  </section>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  draft: { type: Object, required: true }
})

defineEmits(['apply'])

const formattedPrice = computed(() => {
  const num = Number(props.draft?.suggestedPrice)
  return Number.isFinite(num) && num > 0 ? `¥${num.toFixed(2)}` : ''
})

const isPriceOnly = computed(
  () => !props.draft?.title && !props.draft?.description && Boolean(formattedPrice.value)
)

const cardTitle = computed(() => (isPriceOnly.value ? '建议定价' : '商品草稿'))

const sampleSummary = computed(() => {
  const parts = []
  const count = props.draft?.sampleCount
  if (count !== null && count !== undefined && count !== '' && Number.isFinite(Number(count))) {
    parts.push(`样本 ${Number(count)} 条`)
  }
  const median = Number(props.draft?.medianPrice)
  if (Number.isFinite(median) && median > 0) {
    parts.push(`中位价 ¥${median.toFixed(2)}`)
  }
  const min = Number(props.draft?.minPrice)
  const max = Number(props.draft?.maxPrice)
  if (Number.isFinite(min) && min > 0 && Number.isFinite(max) && max > 0) {
    parts.push(`价格区间 ¥${min.toFixed(2)} - ¥${max.toFixed(2)}`)
  } else if (Number.isFinite(min) && min > 0) {
    parts.push(`最低价 ¥${min.toFixed(2)}`)
  } else if (Number.isFinite(max) && max > 0) {
    parts.push(`最高价 ¥${max.toFixed(2)}`)
  }
  return parts.join(' · ')
})
</script>

<style scoped>
.draft-card {
  padding: 10px 12px;
  border: 1px solid #BFD9CC;
  border-radius: var(--radius);
  background: var(--primary-soft);
  font-size: 13px;
}
.draft-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.heading {
  margin: 0;
  font-weight: 600;
  color: var(--text);
}
.draft-badge {
  padding: 1px 7px;
  border-radius: 999px;
  background: var(--surface);
  color: var(--primary);
  font-size: 11px;
  font-weight: 600;
}
.draft-fields {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 5px 10px;
  margin: 8px 0 0;
  padding-top: 8px;
  border-top: 1px solid #DDE2DE;
}
dt { color: var(--text-secondary); white-space: nowrap; }
dd { min-width: 0; margin: 0; overflow-wrap: anywhere; }
.draft-title { font-weight: 600; color: var(--text); }
.draft-price { font-weight: 600; background:#FFD447;color:#3A2E00;padding:1px 8px;border-radius:4px 8px 8px 4px; }
.draft-desc { white-space: pre-wrap; color: var(--text); }
.draft-meta {
  margin: 7px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--text-secondary);
  overflow-wrap: anywhere;
}
.draft-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}
.draft-apply-btn {
  padding: 6px 12px;
  border: 1px solid var(--primary);
  border-radius: 8px;
  background: var(--primary);
  color: #fff;
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
}
.draft-apply-btn:hover {
  background: var(--primary-hover);
}
</style>
