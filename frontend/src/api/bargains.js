import { request } from './http'

export function createBargain({ productId, offerPrice }) {
  return request('/bargains', {
    method: 'POST',
    body: { productId, offerPrice }
  })
}

export function fetchSentBargains() {
  return request('/bargains/sent')
}

export function fetchReceivedBargains() {
  return request('/bargains/received')
}

export function acceptBargain(id) {
  return request(`/bargains/${encodeURIComponent(id)}/accept`, {
    method: 'POST'
  })
}

export function rejectBargain(id) {
  return request(`/bargains/${encodeURIComponent(id)}/reject`, {
    method: 'POST'
  })
}
