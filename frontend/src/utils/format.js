const STATUS_MAP = {
  ON_SALE: { label: '在售', className: 'badge-on-sale' },
  OFF_SHELF: { label: '已下架', className: 'badge-off-shelf' },
  SOLD_OUT: { label: '已售罄', className: 'badge-sold-out' }
}

const ORDER_STATUS_MAP = {
  PENDING_PAYMENT: { label: '待支付', className: 'badge-pending' },
  PAID: { label: '已支付', className: 'badge-paid' },
  COMPLETED: { label: '已完成', className: 'badge-completed' },
  CANCELLED: { label: '已取消', className: 'badge-cancelled' }
}

const BARGAIN_STATUS_MAP = {
  PENDING: { label: '待处理', className: 'badge-pending' },
  ACCEPTED: { label: '已接受', className: 'badge-completed' },
  REJECTED: { label: '已拒绝', className: 'badge-cancelled' },
  EXPIRED: { label: '已过期', className: 'badge-off-shelf' }
}

const WANT_BUY_STATUS_MAP = {
  OPEN: { label: '求购中', className: 'badge-on-sale' },
  CLOSED: { label: '已关闭', className: 'badge-off-shelf' }
}

const NOTIFICATION_TYPE_MAP = {
  WANT_BUY_MATCH: '求购匹配',
  PRODUCT_PRICE_DROP: '降价提醒',
  PRODUCT_UNAVAILABLE: '商品状态变更',
  BARGAIN_OFFER: '收到议价',
  BARGAIN_ACCEPTED: '议价已接受',
  BARGAIN_REJECTED: '议价已拒绝',
  ORDER_CREATED: '收到新订单',
  ORDER_PAID: '订单已支付',
  ORDER_CANCELLED: '订单已取消',
  ORDER_TIMEOUT_CLOSED: '订单超时关闭',
  ORDER_COMPLETED: '交易已完成',
  REVIEW_RECEIVED: '收到评价'
}

export function formatPrice(value) {
  const num = Number(value)
  if (!Number.isFinite(num)) return '¥0.00'
  return `¥${num.toFixed(2)}`
}

export function formatStatus(status) {
  return STATUS_MAP[status]?.label || status || '未知状态'
}

export function statusClass(status) {
  return STATUS_MAP[status]?.className || 'badge-default'
}

export function formatOrderStatus(status) {
  return ORDER_STATUS_MAP[status]?.label || status || '未知状态'
}

export function orderStatusClass(status) {
  return ORDER_STATUS_MAP[status]?.className || 'badge-default'
}

export function formatBargainStatus(status) {
  return BARGAIN_STATUS_MAP[status]?.label || status || '未知状态'
}

export function bargainStatusClass(status) {
  return BARGAIN_STATUS_MAP[status]?.className || 'badge-default'
}

export function formatWantBuyStatus(status) {
  return WANT_BUY_STATUS_MAP[status]?.label || status || '未知状态'
}

export function wantBuyStatusClass(status) {
  return WANT_BUY_STATUS_MAP[status]?.className || 'badge-default'
}

export function formatNotificationType(type) {
  return NOTIFICATION_TYPE_MAP[type] || type || '系统通知'
}

export function formatDateTime(value) {
  if (!value) return '-'
  const normalized = String(value).replace('T', ' ')
  return normalized.slice(0, 19)
}
