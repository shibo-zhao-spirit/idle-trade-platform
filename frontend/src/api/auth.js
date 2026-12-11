import { request } from './http'

export function login(credentials) {
  return request('/auth/login', {
    method: 'POST',
    body: credentials
  })
}

export function register(payload) {
  return request('/auth/register', {
    method: 'POST',
    body: payload
  })
}
