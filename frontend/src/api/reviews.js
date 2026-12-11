import { request } from './http'

export function createReview(orderId, { score, content }) {
  return request(`/orders/${encodeURIComponent(orderId)}/reviews`, {
    method: 'POST',
    body: { score, content }
  })
}
