import { getToken, clearAuth } from '../utils/storage'

const BASE = '/agent-api/api'

export class AgentError extends Error {
  constructor(code, message, status) {
    super(message)
    this.name = 'AgentError'
    this.code = code
    this.status = status
  }
}

/** 与 http.js 的 401 语义一致：清除登录态并跳转登录页 */
export function handleUnauthorized() {
  clearAuth()
  const { pathname, search, hash } = window.location
  if (pathname !== '/login') {
    window.location.assign(`/login?redirect=${encodeURIComponent(pathname + search + hash)}`)
  }
}

function authHeaders(extra = {}) {
  const token = getToken()
  return token ? { ...extra, Authorization: `Bearer ${token}` } : { ...extra }
}

async function toError(response) {
  const body = await response.json().catch(() => null)
  if (response.status === 401) {
    handleUnauthorized()
    return new AgentError('UNAUTHORIZED', body?.message || '登录已失效，请重新登录', 401)
  }
  return new AgentError(
    body?.error || 'REQUEST_FAILED',
    body?.message || `客服服务请求失败（${response.status}）`,
    response.status
  )
}

export async function getHealth() {
  const response = await fetch(`${BASE}/health`)
  if (!response.ok) throw new AgentError('HEALTH_FAILED', '客服状态未知', response.status)
  const body = await response.json()
  return body?.data ?? null
}

async function requestJson(path, options = {}) {
  let response
  try {
    response = await fetch(`${BASE}${path}`, {
      ...options,
      headers: authHeaders(options.headers)
    })
  } catch {
    throw new AgentError('NETWORK_ERROR', '网络异常，请稍后重试')
  }
  if (!response.ok) throw await toError(response)
  const body = await response.json().catch(() => null)
  if (!body || body.success === false) {
    throw new AgentError(
      body?.error || 'BAD_RESPONSE',
      body?.message || '返回内容无法识别，请稍后重试',
      response.status
    )
  }
  return body.data
}

function normalizeScene(scene) {
  return scene === 'seller' ? 'seller' : 'support'
}

export const listSessions = (scene = 'support') =>
  requestJson(`/sessions?scene=${encodeURIComponent(normalizeScene(scene))}`)

export const createSession = (scene = 'support') =>
  requestJson('/sessions', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ scene: normalizeScene(scene) })
  })

export const getSession = (id) => requestJson(`/sessions/${encodeURIComponent(id)}`)

export const deleteSession = (id) =>
  requestJson(`/sessions/${encodeURIComponent(id)}`, { method: 'DELETE' })

export async function confirmAction(actionId) {
  let response
  try {
    response = await fetch(`${BASE}/actions/${encodeURIComponent(actionId)}/confirm`, {
      method: 'POST',
      headers: authHeaders()
    })
  } catch {
    throw new AgentError('NETWORK_ERROR', '网络异常，无法确定是否已取消，请先到订单列表核对')
  }
  if (!response.ok) throw await toError(response)
  const body = await response.json().catch(() => null)
  if (!body || body.success === false) {
    throw new AgentError(
      body?.error || 'BAD_RESPONSE',
      body?.message || '返回内容无法识别，请到订单列表核对',
      response.status
    )
  }
  return body.data
}

function parseEvent(block) {
  let type = ''
  const data = []
  for (const line of block.split('\n')) {
    if (line.startsWith('event:')) type = line.slice(6).trim()
    else if (line.startsWith('data:')) data.push(line.slice(5).replace(/^ /, ''))
  }
  if (!data.length) return null
  try {
    const payload = JSON.parse(data.join('\n'))
    return { type: type || payload.type, data: payload }
  } catch {
    return null
  }
}

/**
 * POST + SSE。收到 done / error 事件后正常返回；
 * 流提前结束抛 CONNECTION_LOST；取消时抛 AbortError。
 */
export async function streamChat({ message, sessionId, scene = 'support', signal, onEvent }) {
  const lost = () => new AgentError('CONNECTION_LOST', '连接中断，回复可能不完整，请重试')
  const rethrow = (error) => {
    throw error.name === 'AbortError' ? error : lost()
  }

  const response = await fetch(`${BASE}/chat/stream`, {
    method: 'POST',
    headers: authHeaders({ 'Content-Type': 'application/json', Accept: 'text/event-stream' }),
    body: JSON.stringify({
      message,
      scene: normalizeScene(scene),
      ...(sessionId ? { sessionId } : {})
    }),
    signal
  }).catch(rethrow)

  if (!response.ok) throw await toError(response)
  if (!response.body) throw new AgentError('STREAM_UNSUPPORTED', '当前浏览器不支持流式响应')

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''

  const emit = (block) => {
    const event = parseEvent(block)
    if (!event) return false
    onEvent(event.type, event.data)
    return event.type === 'done' || event.type === 'error'
  }

  try {
    while (true) {
      const { value, done } = await reader.read().catch(rethrow)
      buffer += done ? decoder.decode() : decoder.decode(value, { stream: true })
      const blocks = buffer.replace(/\r\n/g, '\n').split('\n\n')
      buffer = done ? '' : blocks.pop()
      for (const block of blocks) {
        if (emit(block)) return
      }
      if (done) throw lost()
    }
  } finally {
    reader.cancel().catch(() => {})
  }
}
