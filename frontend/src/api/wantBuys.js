import { request } from './http'

export function createWantBuy({ category, keywords, budget }) {
  return request('/want-buys', {
    method: 'POST',
    body: { category, keywords, budget }
  })
}

export function fetchWantBuys({ page = 1, size = 20 } = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size)
  })
  return request(`/want-buys?${params.toString()}`)
}

export function fetchMyWantBuys() {
  return request('/want-buys/mine')
}

export function closeWantBuy(id) {
  return request(`/want-buys/${encodeURIComponent(id)}/close`, {
    method: 'POST'
  })
}
