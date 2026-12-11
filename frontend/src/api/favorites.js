import { request } from './http'

export function addFavorite(productId) {
  return request(`/favorites/${encodeURIComponent(productId)}`, {
    method: 'POST'
  })
}

export function removeFavorite(productId) {
  return request(`/favorites/${encodeURIComponent(productId)}`, {
    method: 'DELETE'
  })
}

export function fetchMyFavorites() {
  return request('/favorites/mine')
}
