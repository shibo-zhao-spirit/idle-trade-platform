<script setup>
import { computed } from 'vue'

const props = defineProps({
  tool: { type: String, default: '' },
  result: { type: null, default: null },
  done: Boolean,
})

const STATUS = {
  PENDING_PAYMENT: '待支付',
  PAID: '已支付',
  CANCELLED: '已取消',
  COMPLETED: '已完成',
  ON_SALE: '在售',
  SOLD: '已售出',
  OFF_SHELF: '已下架',
}
const ORDER_FIELDS = [
  ['订单号', ['orderNo', 'orderNumber', 'orderId', 'id']],
  ['商品', ['productTitle', 'productName', 'product.title', 'product.name', 'title']],
  ['金额', ['amount', 'totalAmount', 'payAmount', 'price'], 'money'],
  ['状态', ['status', 'orderStatus'], 'status'],
]
const CONFIGS = {
  query_my_orders: {
    title: '订单查询结果',
    wrappers: ['orders', 'records', 'items', 'list', 'content', 'data'],
    fields: ORDER_FIELDS,
  },
  query_product: {
    title: '商品详情',
    wrappers: ['product', 'products', 'records', 'items', 'list', 'data'],
    fields: [
      ['标题', ['title', 'name', 'productTitle']],
      ['价格', ['price', 'amount'], 'money'],
      ['库存', ['stock', 'quantity', 'inventory']],
      ['状态', ['status'], 'status'],
    ],
  },
  cancel_order: {
    title: '取消订单',
    wrappers: ['order', 'data'],
    fields: [...ORDER_FIELDS, ['说明', ['message', 'reason']]],
  },
}

const config = computed(
  () => CONFIGS[props.tool] || { title: `工具结果 ${props.tool}`, wrappers: [], fields: [] },
)

const items = computed(() => {
  const result = props.result
  if (result == null) return []
  if (Array.isArray(result)) return result
  for (const key of config.value.wrappers) {
    const value = result[key]
    if (value && typeof value === 'object') return Array.isArray(value) ? value : [value]
  }
  return [result]
})

const cancelled = computed(
  () =>
    props.tool === 'cancel_order' &&
    (props.done || props.result?.success === true || items.value[0]?.status === 'CANCELLED'),
)

function format(value, type) {
  if (type === 'money' && Number.isFinite(Number(value))) return `¥${Number(value).toFixed(2)}`
  if (type === 'status') return STATUS[value] || String(value)
  if (value == null) return '-'
  return typeof value === 'object' ? JSON.stringify(value) : String(value)
}

function rows(item) {
  if (item === null || typeof item !== 'object') return [['内容', format(item)]]
  const known = config.value.fields.flatMap(([label, keys, type]) => {
    for (const key of keys) {
      const value = key.split('.').reduce((obj, k) => obj?.[k], item)
      if (value != null && value !== '') return [[label, format(value, type)]]
    }
    return []
  })
  if (known.length) return known
  return Object.entries(item)
    .filter(([key]) => key !== 'success')
    .map(([key, value]) => [key, format(value)])
}
</script>

<template>
  <section class="card">
    <strong>{{ cancelled ? '✓ 订单已取消' : config.title }}</strong>
    <p v-if="!items.length && !done" class="empty">暂无记录</p>
    <dl v-for="(item, i) in items" :key="i">
      <template v-for="[label, value] in rows(item)" :key="label">
        <dt>{{ label }}</dt>
        <dd>{{ value }}</dd>
      </template>
    </dl>
  </section>
</template>

<style scoped>
dl { display: grid; grid-template-columns: max-content minmax(0, 1fr); gap: 2px 12px; margin: 8px 0 0; padding-top: 8px; border-top: 1px solid var(--border); font-size: 14px; }
dt, .empty { color: var(--muted); }
dd { margin: 0; overflow-wrap: anywhere; }
</style>
