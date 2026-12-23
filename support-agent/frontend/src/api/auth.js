import { ApiError, clearAuth, request, setAuth } from './http'

export async function login(username, password) {
  const data = await request('/trade-api/api/auth/login', {
    method: 'POST',
    auth: false,
    body: { username, password },
  })
  const token = data?.token || data?.accessToken
  if (!token) throw new ApiError('登录响应中缺少 token')
  setAuth(token, username)
}

export const logout = clearAuth
