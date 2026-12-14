<template>
  <div class="tool-card">
    <p class="heading">{{ title || TITLES[tool] || '查询结果' }}</p>
    <p v-if="!entries.length && !title" class="empty">没有查到记录</p>
    <dl v-for="(entry, index) in entries" :key="index">
      <template v-for="row in toRows(entry)" :key="row.label">
        <dt>{{ row.label }}</dt>
        <dd>{{ row.value }}</dd>
      </template>
    </dl>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  tool: { type: String, default: '' },
  result: { type: null, default: null },
  title: { type: String, default: '' }
})

const TITLES = { query_my_orders: '我的订单', query_product: '商品信息', cancel_order: '取消结果' }
const STATUS = {
  PENDING_PAYMENT: '待支付',
  PAID: '已支付',
  CANCELLED: '已取消',
  COMPLETED: '已完成',
  ON_SALE: '在售',
  SOLD: '已售出',
  OFF_SHELF: '已下架'
}
const ORDER_STATUS = ['PENDING_PAYMENT', 'PAID', 'CANCELLED', 'COMPLETED']
const LIST_KEYS = ['orders', 'products', 'items', 'records', 'list', 'content']

const isObject = (value) => value !== null && typeof value === 'object' && !Array.isArray(value)
const display = (value) => (typeof value === 'object' ? JSON.stringify(value) : String(value))
const money = (value) => (Number.isFinite(Number(value)) ? `¥${Number(value).toFixed(2)}` : display(value))

const entries = computed(() => {
  let value = props.result
  if (typeof value === 'string') {
    try {
      value = JSON.parse(value)
    } catch {
      // 普通文本，原样展示
    }
  }
  if (Array.isArray(value)) return value
  if (isObject(value)) {
    const key = LIST_KEYS.find((k) => Array.isArray(value[k]))
    if (key) return value[key]
    const inner = value.order || value.product
    if (isObject(inner)) return [inner]
  }
  return value === null || value === undefined || value === '' ? [] : [value]
})

function toRows(item) {
  if (!isObject(item)) return [{ label: '结果', value: display(item) }]

  const isOrder =
    item.orderNo !== undefined ||
    item.orderId !== undefined ||
    ['query_my_orders', 'cancel_order'].includes(props.tool) ||
    ORDER_STATUS.includes(item.status)

  const known = [
    [isOrder ? '订单号' : '编号', ['orderNo', 'orderId', 'id']],
    ['商品', ['productTitle', 'title']],
    [isOrder ? '金额' : '价格', ['amount', 'totalAmount', 'price'], money],
    ['状态', ['status'], (value) => STATUS[value] || display(value)],
    ['库存', ['stock']]
  ]

  const used = new Set()
  const rows = []
  const filled = (value) => value !== undefined && value !== null && value !== ''

  for (const [label, keys, format = display] of known) {
    const key = keys.find((k) => filled(item[k]))
    if (!key) continue
    keys.forEach((k) => used.add(k))
    rows.push({ label, value: format(item[key]) })
  }
  for (const [key, value] of Object.entries(item)) {
    if (!used.has(key) && filled(value)) rows.push({ label: key, value: display(value) })
  }
  return rows
}
</script>

<style scoped>
.tool-card {
  padding: 10px 12px;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--surface);
  font-size: 13px;
}
.heading { margin: 0; font-weight: 600; }
.empty { margin: 6px 0 0; color: var(--text-secondary); }
dl {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 4px 12px;
  margin: 8px 0 0;
  padding-top: 8px;
  border-top: 1px solid var(--border);
}
dt { color: var(--text-secondary); }
dd { min-width: 0; margin: 0; overflow-wrap: anywhere; }
</style>
