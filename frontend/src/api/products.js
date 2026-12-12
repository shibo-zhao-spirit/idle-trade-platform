import { request } from './http'

export function fetchProducts({ page = 1, size = 20, category = '', keyword = '' } = {}) {
  const params = new URLSearchParams()
  params.set('page', String(page))
  params.set('size', String(size))
  if (category && category.trim()) {
    params.set('category', category.trim())
  }
  if (keyword && keyword.trim()) {
    params.set('keyword', keyword.trim())
  }
  return request(`/products?${params.toString()}`)
}

export function fetchMyProducts({ page = 1, size = 20 } = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size)
  })
  return request(`/products/mine?${params.toString()}`)
}

export function fetchProductDetail(id) {
  return request(`/products/${encodeURIComponent(id)}`)
}

export function createProduct(payload) {
  return request('/products', {
    method: 'POST',
    body: payload
  })
}

export function updateProduct(id, payload) {
  return request(`/products/${encodeURIComponent(id)}`, {
    method: 'PUT',
    body: payload
  })
}

export function updateProductStatus(id, status) {
  const params = new URLSearchParams({ status })
  return request(`/products/${encodeURIComponent(id)}/status?${params.toString()}`, {
    method: 'PATCH'
  })
}
