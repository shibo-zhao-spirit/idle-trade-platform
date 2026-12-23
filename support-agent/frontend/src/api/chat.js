import { ApiError, request, send, toJson } from './http'

export const getHealth = () => request('/agent-api/api/health')

export const listSessions = (scene = 'support') =>
  request(`/agent-api/api/sessions?scene=${encodeURIComponent(normalizeScene(scene))}`)

export const createSession = (scene = 'support') =>
  request('/agent-api/api/sessions', {
    method: 'POST',
    body: { scene: normalizeScene(scene) },
  })

export const getSession = (id) =>
  request(`/agent-api/api/sessions/${encodeURIComponent(id)}`)

export const deleteSession = (id) =>
  request(`/agent-api/api/sessions/${encodeURIComponent(id)}`, { method: 'DELETE' })

export const confirmAction = (actionId) =>
  request(`/agent-api/api/actions/${encodeURIComponent(actionId)}/confirm`, { method: 'POST' })

function parseFrame(frame) {
  let event = 'message'
  const data = []
  for (const line of frame.split('\n')) {
    if (line.startsWith('event:')) event = line.slice(6).trim()
    else if (line.startsWith('data:')) data.push(line.slice(5).replace(/^ /, ''))
  }
  if (!data.length) return null
  try {
    return { event, data: JSON.parse(data.join('\n')) }
  } catch {
    return null
  }
}

function normalizeScene(scene) {
  return scene === 'seller' ? 'seller' : 'support'
}

export async function streamChat({ sessionId, message, scene = 'support', signal }, onEvent) {
  const res = await send('/agent-api/api/chat/stream', {
    method: 'POST',
    headers: { Accept: 'text/event-stream' },
    body: { message, scene: normalizeScene(scene), ...(sessionId && { sessionId }) },
    signal,
  })
  if (!res.ok || !res.headers.get('content-type')?.includes('text/event-stream')) {
    await toJson(res)
    throw new ApiError('服务未返回事件流')
  }

  const reader = res.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  let finished = false

  const dispatch = (frame) => {
    const parsed = parseFrame(frame)
    if (!parsed) return
    if (parsed.event === 'done' || parsed.event === 'error') finished = true
    onEvent(parsed.event, parsed.data)
  }

  try {
    while (!finished) {
      const { value, done } = await reader.read()
      buffer += done ? decoder.decode() : decoder.decode(value, { stream: true })
      const frames = buffer.replace(/\r\n/g, '\n').split('\n\n')
      buffer = frames.pop()
      frames.forEach(dispatch)
      if (done) break
    }
    if (!finished && buffer.trim()) dispatch(buffer)
  } finally {
    reader.cancel().catch(() => {})
  }

  if (!finished) throw new ApiError('连接中断，回复可能不完整', { code: 'STREAM_INTERRUPTED' })
}
