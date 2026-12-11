import { ref } from 'vue'
import { fetchUnreadCount } from '../api/notifications'
import { getToken } from './storage'

export const unreadCount = ref(0)

export async function refreshUnreadCount() {
  if (!getToken()) {
    unreadCount.value = 0
    return 0
  }
  try {
    const count = await fetchUnreadCount()
    const normalized = Number(count ?? 0)
    unreadCount.value = Number.isFinite(normalized) && normalized >= 0 ? normalized : 0
  } catch {
    // Keep existing count if header refresh fails transiently
  }
  return unreadCount.value
}

export function resetUnreadCount() {
  unreadCount.value = 0
}
