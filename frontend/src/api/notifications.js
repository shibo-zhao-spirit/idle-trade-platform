import { request } from './http'

export function fetchMyNotifications({ page = 1, size = 20 } = {}) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size)
  })
  return request(`/notifications/mine?${params.toString()}`)
}

export function fetchUnreadCount() {
  return request('/notifications/unread-count')
}

export function markNotificationRead(id) {
  return request(`/notifications/${encodeURIComponent(id)}/read`, {
    method: 'POST'
  })
}
