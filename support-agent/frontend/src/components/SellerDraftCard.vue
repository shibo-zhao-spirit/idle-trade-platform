<script setup>
import { computed } from 'vue'

const props = defineProps({
  draft: { type: Object, required: true },
})

const formattedPrice = computed(() => {
  const num = Number(props.draft?.suggestedPrice)
  return Number.isFinite(num) && num > 0 ? `¥${num.toFixed(2)}` : ''
})

const isPriceOnly = computed(
  () => !props.draft?.title && !props.draft?.description && Boolean(formattedPrice.value),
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

<template>
  <section class="card draft-card" :aria-label="cardTitle">
    <div class="draft-head">
      <strong>{{ cardTitle }}</strong>
      <span class="draft-tag">卖家助手生成</span>
    </div>
    <dl class="draft-fields">
      <template v-if="draft?.title">
        <dt>商品标题</dt>
        <dd class="draft-title">{{ draft.title }}</dd>
      </template>
      <template v-if="formattedPrice">
        <dt>建议售价</dt>
        <dd class="draft-price">{{ formattedPrice }}</dd>
      </template>
      <template v-if="draft?.description">
        <dt>商品描述</dt>
        <dd class="draft-desc">{{ draft.description }}</dd>
      </template>
    </dl>
    <p v-if="sampleSummary" class="draft-meta">{{ sampleSummary }}</p>
    <p v-if="draft?.priceNote" class="draft-meta">{{ draft.priceNote }}</p>
  </section>
</template>

<style scoped>
.draft-card {
  border-color: #bfdbfe;
  background: #f8fbff;
}
.draft-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.draft-tag {
  padding: 2px 8px;
  border-radius: 999px;
  background: #eff6ff;
  color: var(--primary);
  font-size: 12px;
  font-weight: 500;
}
.draft-fields {
  display: grid;
  grid-template-columns: max-content minmax(0, 1fr);
  gap: 6px 12px;
  margin: 10px 0 0;
  padding-top: 10px;
  border-top: 1px solid var(--border);
  font-size: 14px;
}
dt { color: var(--muted); }
dd { margin: 0; overflow-wrap: anywhere; }
.draft-title { font-weight: 600; }
.draft-price { color: #e11d48; font-weight: 600; }
.draft-desc { white-space: pre-wrap; }
.draft-meta {
  margin: 8px 0 0;
  color: var(--muted);
  font-size: 12px;
  line-height: 1.5;
  overflow-wrap: anywhere;
}
</style>
