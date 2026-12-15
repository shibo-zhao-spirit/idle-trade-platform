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
  SOLD_OUT: '已售罄',
  OFF_SHELF: '已下架',
  PUBLISHED: '已发布',
}
const ORDER_STATUS = new Set(['PENDING_PAYMENT', 'PAID', 'CANCELLED', 'COMPLETED'])
const PRODUCT_STATUS = new Set(['ON_SALE', 'SOLD', 'SOLD_OUT', 'OFF_SHELF', 'PUBLISHED'])
const LIST_WRAPPERS = ['orders', 'products', 'records', 'items', 'list', 'content', 'data']
const SINGLE_WRAPPERS = ['order', 'product', 'draft', 'productDraft', 'generated', 'listing', 'data']

const ORDER_FIELDS = [
  ['订单号', ['orderNo', 'orderNumber', 'orderId', 'id']],
  ['商品', ['productTitle', 'productName', 'product.title', 'product.name', 'title']],
  ['金额', ['amount', 'totalAmount', 'payAmount', 'price'], 'money'],
  ['状态', ['status', 'orderStatus'], 'status'],
]
const PRODUCT_FIELDS = [
  ['标题', ['title', 'productTitle', 'name']],
  ['分类', ['category']],
  ['价格', ['price', 'amount', 'suggestedPrice'], 'money'],
  ['库存', ['stock', 'quantity', 'inventory']],
  ['状态', ['status', 'productStatus'], 'status'],
]
const DRAFT_FIELDS = [
  ['标题', ['title', 'productTitle']],
  ['建议价', ['suggestedPrice', 'recommendedPrice', 'recommendPrice', 'priceSuggestion', 'suggested_price', 'price'], 'money'],
  ['描述', ['description', 'productDescription', 'desc']],
  ['说明', ['priceNote', 'message', 'reason']],
]
const PRICE_REF_FIELDS = [
  ['建议价', ['suggestedPrice', 'recommendedPrice', 'recommendPrice', 'priceSuggestion', 'suggested_price'], 'money'],
  ['样本数', ['sampleCount']],
  ['中位价', ['medianPrice'], 'money'],
  ['最低价', ['minPrice'], 'money'],
  ['最高价', ['maxPrice'], 'money'],
  ['参考说明', ['priceNote', 'message', 'reason']],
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
    fields: PRODUCT_FIELDS,
  },
  query_my_products: {
    title: '我的在售商品',
    wrappers: ['products', 'records', 'items', 'list', 'content', 'data', 'product'],
    fields: PRODUCT_FIELDS,
  },
  publish_product: {
    title: '商品发布结果',
    wrappers: ['product', 'data', 'item'],
    fields: [['商品编号', ['productId', 'id']], ...PRODUCT_FIELDS, ['说明', ['message', 'reason']]],
  },
  create_product: {
    title: '商品发布结果',
    wrappers: ['product', 'data', 'item'],
    fields: [['商品编号', ['productId', 'id']], ...PRODUCT_FIELDS, ['说明', ['message', 'reason']]],
  },
  generate_product_draft: {
    title: '卖家助手生成结果',
    wrappers: ['draft', 'productDraft', 'generated', 'listing', 'data'],
    fields: DRAFT_FIELDS,
  },
  generate_listing: {
    title: '卖家助手生成结果',
    wrappers: ['draft', 'productDraft', 'generated', 'listing', 'data'],
    fields: DRAFT_FIELDS,
  },
  draft_product: {
    title: '卖家助手生成结果',
    wrappers: ['draft', 'productDraft', 'generated', 'listing', 'data'],
    fields: DRAFT_FIELDS,
  },
  suggest_price: {
    title: '价格参考',
    wrappers: ['draft', 'productDraft', 'generated', 'listing', 'data'],
    fields: PRICE_REF_FIELDS,
  },
  price_reference: {
    title: '价格参考',
    wrappers: ['draft', 'productDraft', 'generated', 'listing', 'data'],
    fields: PRICE_REF_FIELDS,
  },
  cancel_order: {
    title: '取消订单',
    wrappers: ['order', 'data'],
    fields: [...ORDER_FIELDS, ['说明', ['message', 'reason']]],
  },
  confirm_action: {
    title: '操作结果',
    wrappers: ['order', 'product', 'data'],
    fields: [],
  },
}

const isObj = (v) => v !== null && typeof v === 'object' && !Array.isArray(v)

function looksLikeOrder(item) {
  if (!isObj(item)) return false
  return (
    item.orderNo != null ||
    item.orderNumber != null ||
    item.orderId != null ||
    ORDER_STATUS.has(item.status) ||
    ORDER_STATUS.has(item.orderStatus)
  )
}

function looksLikeProduct(item) {
  if (!isObj(item) || looksLikeOrder(item)) return false
  const hasTitle = item.title != null || item.productTitle != null || item.name != null
  const hasProductProp =
    item.price != null ||
    item.stock != null ||
    item.quantity != null ||
    item.inventory != null ||
    item.status != null ||
    item.productStatus != null ||
    PRODUCT_STATUS.has(item.status)
  return hasTitle && hasProductProp
}

function looksLikePriceRef(item) {
  if (!isObj(item)) return false
  return (
    'sampleCount' in item ||
    'medianPrice' in item ||
    'minPrice' in item ||
    'maxPrice' in item ||
    Array.isArray(item.prices) ||
    (item.suggestedPrice !== undefined && !item.title && !item.description)
  )
}

function looksLikeDraft(item) {
  if (!isObj(item)) return false
  return Boolean(
    (item.title || item.productTitle) &&
      (item.description || item.productDescription || item.desc || item.suggestedPrice != null),
  )
}

const parsedResult = computed(() => {
  let result = props.result
  if (typeof result === 'string') {
    try {
      result = JSON.parse(result)
    } catch {
      // 普通文本，原样展示
    }
  }
  return result
})

function inferConfig(raw) {
  const fallbackTitle = props.tool ? `工具结果 ${props.tool}` : '操作结果'
  if (!raw || typeof raw !== 'object') {
    return { title: fallbackTitle, wrappers: [], fields: [] }
  }
  let list = Array.isArray(raw) ? raw : null
  let listKey = ''
  if (!list) {
    for (const key of LIST_WRAPPERS) {
      if (Array.isArray(raw[key])) {
        list = raw[key]
        listKey = key
        break
      }
    }
  }
  if (list) {
    const sample = list.find((item) => isObj(item))
    if (looksLikeOrder(sample) || listKey === 'orders') {
      return { title: '订单查询结果', wrappers: LIST_WRAPPERS, fields: ORDER_FIELDS }
    }
    if (looksLikeProduct(sample) || listKey === 'products') {
      return { title: '我的在售商品', wrappers: LIST_WRAPPERS, fields: PRODUCT_FIELDS }
    }
    return { title: '查询结果', wrappers: LIST_WRAPPERS, fields: PRODUCT_FIELDS }
  }

  let single = raw
  for (const key of SINGLE_WRAPPERS) {
    if (isObj(raw[key])) {
      single = raw[key]
      break
    }
  }
  if (looksLikeOrder(single)) {
    return { title: '订单信息', wrappers: SINGLE_WRAPPERS, fields: ORDER_FIELDS }
  }
  if (looksLikePriceRef(single)) {
    return { title: '价格参考', wrappers: SINGLE_WRAPPERS, fields: PRICE_REF_FIELDS }
  }
  if (looksLikeProduct(single)) {
    return { title: '商品详情', wrappers: SINGLE_WRAPPERS, fields: PRODUCT_FIELDS }
  }
  if (looksLikeDraft(single)) {
    return { title: '卖家助手生成结果', wrappers: SINGLE_WRAPPERS, fields: DRAFT_FIELDS }
  }
  return { title: fallbackTitle, wrappers: [], fields: [] }
}

const config = computed(() => CONFIGS[props.tool] || inferConfig(parsedResult.value))

const items = computed(() => {
  const result = parsedResult.value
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

const published = computed(
  () =>
    (props.tool === 'publish_product' || props.tool === 'create_product') &&
    (props.done || props.result?.success === true || items.value[0]?.status === 'ON_SALE'),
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
    <strong>{{ cancelled ? '✓ 订单已取消' : published ? '✓ 商品已发布' : config.title }}</strong>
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
