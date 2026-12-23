const TOKEN_KEY = 'itsa_token'
const USER_KEY = 'itsa_user'

let unauthorizedHandler = () => {}

export const getToken = () => localStorage.getItem(TOKEN_KEY) || ''
export const getUsername = () => localStorage.getItem(USER_KEY) || ''

export function setAuth(token, username) {
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(USER_KEY, username)
}

export function clearAuth() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export function setUnauthorizedHandler(fn) {
  unauthorizedHandler = fn
}

export class ApiError extends Error {
  constructor(message, { code, status = 0 } = {}) {
    super(message)
    this.name = 'ApiError'
    this.code = code || 'UNKNOWN'
    this.status = status
  }
}

export async function send(url, { auth = true, headers, body, ...options } = {}) {
  const token = getToken()
  let res
  try {
    res = await fetch(url, {
      ...options,
      headers: {
        ...(body !== undefined && { 'Content-Type': 'application/json' }),
        ...(auth && token && { Authorization: `Bearer ${token}` }),
        ...headers,
      },
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch (e) {
    if (e.name === 'AbortError') throw e
    throw new ApiError('网络异常，请确认后端服务已启动', { code: 'NETWORK_ERROR' })
  }
  if (auth && res.status === 401) {
    if (getToken() === token) {
      clearAuth()
      unauthorizedHandler()
    }
    throw new ApiError('登录已过期，请重新登录', { code: 'UNAUTHORIZED', status: 401 })
  }
  return res
}

export async function toJson(res) {
  const json = await res.json().catch(() => null)
  if (!res.ok || json?.success === false) {
    throw new ApiError(json?.message || `请求失败（HTTP ${res.status}），请稍后重试`, {
      code: json?.error,
      status: res.status,
    })
  }
  if (!json) throw new ApiError('服务响应格式错误', { status: res.status })
  return json.data ?? json
}

export async function request(url, options) {
  return toJson(await send(url, options))
}
