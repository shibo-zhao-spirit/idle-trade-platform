import { request } from './http'

export function createOrder(productId) {
  return request('/orders', {
    method: 'POST',
    body: { productId }
  })
}

export function fetchMyOrders({ page = 1, size = 10 } = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size)
  })
  return request(`/orders/mine?${params.toString()}`)
}

export function fetchSoldOrders({ page = 1, size = 10 } = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size)
  })
  return request(`/orders/sold?${params.toString()}`)
}

export function fetchOrderDetail(id) {
  return request(`/orders/${encodeURIComponent(id)}`)
}

export function payOrderCallback({ orderId, paymentSerialNo, amount }) {
  return request('/orders/pay-callback', {
    method: 'POST',
    body: { orderId, paymentSerialNo, amount }
  })
}

export function completeOrder(id) {
  return request(`/orders/${encodeURIComponent(id)}/complete`, {
    method: 'POST'
  })
}

export function cancelOrder(id) {
  return request(`/orders/${encodeURIComponent(id)}/cancel`, {
    method: 'POST'
  })
}
