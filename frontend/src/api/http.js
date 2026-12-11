import router from '../router'
import { clearAuth, getToken } from '../utils/storage'

const API_BASE = '/api'

export async function request(path, options = {}) {
  const { method = 'GET', body, headers = {} } = options
  const token = getToken()

  const requestHeaders = {
    ...headers
  }

  if (body !== undefined && !requestHeaders['Content-Type']) {
    requestHeaders['Content-Type'] = 'application/json'
  }

  if (token) {
    requestHeaders.Authorization = `Bearer ${token}`
  }

  const response = await fetch(`${API_BASE}${path}`, {
    method,
    headers: requestHeaders,
    body: body !== undefined ? JSON.stringify(body) : undefined
  })

  let payload = null
  const contentType = response.headers.get('content-type') || ''
  if (contentType.includes('application/json')) {
    payload = await response.json().catch(() => null)
  }

  if (response.status === 401) {
    clearAuth()
    const currentRoute = router.currentRoute.value
    if (currentRoute.path !== '/login' && currentRoute.path !== '/register') {
      router.replace({
        path: '/login',
        query: currentRoute.fullPath && currentRoute.fullPath !== '/' ? { redirect: currentRoute.fullPath } : undefined
      })
    }
    throw new Error(payload?.message || '登录状态已失效，请重新登录')
  }

  if (!response.ok || !payload?.success) {
    throw new Error(payload?.message || `请求失败（${response.status}）`)
  }

  return payload.data
}
