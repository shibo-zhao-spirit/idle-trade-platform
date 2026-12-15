<template>
  <div class="tool-card">
    <p class="heading">{{ heading }}</p>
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

const TITLES = {
  query_my_orders: '我的订单',
  query_product: '商品信息',
  query_my_products: '我的在售商品',
  publish_product: '商品发布结果',
  create_product: '商品发布结果',
  generate_product_draft: '卖家助手生成结果',
  generate_listing: '卖家助手生成结果',
  draft_product: '卖家助手生成结果',
  suggest_price: '估价建议',
  price_reference: '价格参考',
  cancel_order: '取消结果'
}
const STATUS = {
  PENDING_PAYMENT: '待支付',
  PAID: '已支付',
  CANCELLED: '已取消',
  COMPLETED: '已完成',
  ON_SALE: '在售',
  SOLD: '已售出',
  SOLD_OUT: '已售罄',
  OFF_SHELF: '已下架',
  PUBLISHED: '已发布'
}
const ORDER_STATUS = ['PENDING_PAYMENT', 'PAID', 'CANCELLED', 'COMPLETED']
const LIST_KEYS = ['orders', 'products', 'items', 'records', 'list', 'content', 'data']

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

const isPriceRefItem = (item) =>
  isObject(item) &&
  (['price_reference', 'suggest_price'].includes(props.tool) ||
    item.sampleCount !== undefined ||
    item.medianPrice !== undefined ||
    item.minPrice !== undefined ||
    item.maxPrice !== undefined ||
    Array.isArray(item.prices) ||
    (item.suggestedPrice !== undefined && !item.title && !item.description))

const heading = computed(() => {
  if (props.title) return props.title
  if (TITLES[props.tool]) return TITLES[props.tool]
  const first = entries.value[0]
  if (isPriceRefItem(first)) return '价格参考'
  if (
    isObject(first) &&
    (first.orderNo !== undefined || first.orderId !== undefined || ORDER_STATUS.includes(first.status))
  ) {
    return '我的订单'
  }
  if (isObject(first) && (first.title !== undefined || first.productTitle !== undefined)) {
    return '我的在售商品'
  }
  return '查询结果'
})

function toRows(item) {
  if (!isObject(item)) return [{ label: '结果', value: display(item) }]

  const filled = (value) => value !== undefined && value !== null && value !== ''

  if (isPriceRefItem(item)) {
    const priceKnown = [
      ['建议价', ['suggestedPrice', 'recommendedPrice', 'recommendPrice', 'priceSuggestion', 'suggested_price'], money],
      ['样本数', ['sampleCount']],
      ['中位价', ['medianPrice'], money],
      ['最低价', ['minPrice'], money],
      ['最高价', ['maxPrice'], money],
      ['参考说明', ['priceNote', 'message', 'reason']]
    ]
    const priceRows = []
    for (const [label, keys, format = display] of priceKnown) {
      const key = keys.find((k) => filled(item[k]))
      if (!key) continue
      priceRows.push({ label, value: format(item[key]) })
    }
    if (priceRows.length) return priceRows
  }

  const isOrder =
    item.orderNo !== undefined ||
    item.orderId !== undefined ||
    ['query_my_orders', 'cancel_order'].includes(props.tool) ||
    ORDER_STATUS.includes(item.status)

  const known = [
    [isOrder ? '订单号' : '编号', ['orderNo', 'orderId', 'productId', 'id']],
    [props.tool === 'query_my_products' ? '标题' : '商品', ['productTitle', 'title', 'name']],
    ['分类', ['category']],
    [
      isOrder ? '金额' : '价格',
      ['amount', 'totalAmount', 'price', 'suggestedPrice', 'recommendedPrice'],
      money
    ],
    ['状态', ['status', 'productStatus'], (value) => STATUS[value] || display(value)],
    ['库存', ['stock', 'quantity', 'inventory']]
  ]

  const used = new Set()
  const rows = []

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
