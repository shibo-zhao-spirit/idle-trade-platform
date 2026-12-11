const TOKEN_KEY = 'campus_trade_token'
const USER_KEY = 'campus_trade_user'
const REVIEWED_ORDERS_PREFIX = 'campus_trade_reviewed_orders_'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function getUser() {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw)
  } catch {
    return null
  }
}

export function setAuth(authData) {
  if (!authData?.token) return
  localStorage.setItem(TOKEN_KEY, authData.token)
  localStorage.setItem(
    USER_KEY,
    JSON.stringify({
      userId: authData.userId,
      username: authData.username,
      nickname: authData.nickname
    })
  )
}

export function clearAuth() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

function reviewedOrdersKey(userId) {
  const id = userId ?? getUser()?.userId ?? 'guest'
  return `${REVIEWED_ORDERS_PREFIX}${id}`
}

export function getReviewedOrderIds(userId) {
  const raw = localStorage.getItem(reviewedOrdersKey(userId))
  if (!raw) return []
  try {
    const parsed = JSON.parse(raw)
    return Array.isArray(parsed) ? parsed.filter((id) => Number.isFinite(Number(id))).map(Number) : []
  } catch {
    return []
  }
}

export function addReviewedOrderId(orderId, userId) {
  const numericId = Number(orderId)
  if (!Number.isFinite(numericId)) return
  const current = getReviewedOrderIds(userId)
  if (current.includes(numericId)) return
  localStorage.setItem(reviewedOrdersKey(userId), JSON.stringify([numericId, ...current]))
}
