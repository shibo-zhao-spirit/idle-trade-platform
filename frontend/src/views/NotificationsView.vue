<template>
  <section>
    <div class="page-header">
      <div>
        <h1 class="page-title">消息通知</h1>
        <p class="page-subtitle">求购匹配、收藏商品降价或状态变更提醒</p>
      </div>
      <div style="display: flex; gap: 8px; flex-wrap: wrap;">
        <button
          type="button"
          class="btn btn-outline"
          :disabled="loading || markingAll || !hasUnread"
          @click="handleMarkAllRead"
        >
          {{ markingAll ? '标记中...' : '全部标为已读' }}
        </button>
        <button type="button" class="btn btn-outline" :disabled="loading || markingAll" @click="loadNotifications">
          刷新列表
        </button>
      </div>
    </div>

    <div v-if="feedbackMessage" class="alert alert-success">{{ feedbackMessage }}</div>
    <div v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</div>

    <div v-if="loading" class="card empty-state">正在加载通知列表...</div>

    <div v-else-if="records.length === 0" class="card empty-state">
      <p style="margin: 0;">暂无消息通知</p>
    </div>

    <template v-else>
      <div class="record-list">
        <article
          v-for="item in records"
          :key="item.id"
          class="card record-item notification-item"
          :class="{
            'notification-unread': !item.isRead,
            'is-clickable': !item.isRead || getRelatedRoute(item)
          }"
          @click="handleOpen(item)"
        >
          <div class="record-main">
            <div class="record-info">
              <div class="record-badges">
                <span v-if="!item.isRead" class="badge badge-pending">
                  <span class="unread-dot" aria-hidden="true" />
                  未读
                </span>
                <span v-else class="badge badge-default">已读</span>
                <span class="badge badge-category">{{ formatNotificationType(item.type) }}</span>
                <span class="stock-text">{{ formatDateTime(item.createdAt) }}</span>
              </div>

              <h2 class="product-title">{{ formatNotificationTitle(item) }}</h2>
              <p v-if="item.content" class="notification-content">{{ item.content }}</p>
            </div>

            <div class="record-actions">
              <button
                v-if="getRelatedRoute(item)"
                type="button"
                class="btn btn-outline btn-sm"
                :disabled="markingId === item.id || (markingAll && !item.isRead)"
                @click.stop="handleOpen(item)"
              >
                {{ RELATED_LABELS[item.relatedType] }}
              </button>
              <button
                v-if="!item.isRead"
                type="button"
                class="btn btn-outline btn-sm"
                :disabled="markingId === item.id || markingAll"
                @click.stop="handleMarkRead(item)"
              >
                {{ markingId === item.id ? '处理中...' : '标记已读' }}
              </button>
            </div>
          </div>
        </article>
      </div>

      <div v-if="totalPages > 1" class="pagination">
        <button
          type="button"
          class="btn btn-outline btn-sm"
          :disabled="page <= 1 || loading"
          @click="changePage(page - 1)"
        >
          上一页
        </button>
        <span class="pagination-info">
          第 {{ current }} / {{ totalPages }} 页（共 {{ total }} 条）
        </span>
        <button
          type="button"
          class="btn btn-outline btn-sm"
          :disabled="page >= totalPages || loading"
          @click="changePage(page + 1)"
        >
          下一页
        </button>
      </div>
    </template>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchMyNotifications, markNotificationRead } from '../api/notifications'
import { formatDateTime, formatNotificationType } from '../utils/format'
import { refreshUnreadCount, unreadCount } from '../utils/notificationBadge'

const RELATED_LABELS = { PRODUCT: '查看商品', ORDER: '查看订单', BARGAIN: '查看议价' }
const RELATED_LIST_PATHS = { ORDER: '/orders', BARGAIN: '/bargains' }

const router = useRouter()

const records = ref([])
const page = ref(1)
const size = ref(20)
const current = ref(1)
const total = ref(0)
const loading = ref(false)
const markingId = ref(null)
const markingAll = ref(false)
const errorMessage = ref('')
const feedbackMessage = ref('')

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size.value)))
const hasUnread = computed(() => records.value.some((item) => !item.isRead) || unreadCount.value > 0)

function formatNotificationTitle(item) {
  const raw = item?.title
  if (raw && String(raw).trim()) {
    return String(raw).trim()
  }
  return formatNotificationType(item?.type)
}

function getRelatedRoute(item) {
  const { relatedType, relatedId } = item || {}
  const hasId = relatedId !== null && relatedId !== undefined
  if (relatedType === 'PRODUCT') {
    return hasId ? { path: `/products/${relatedId}` } : null
  }
  const path = RELATED_LIST_PATHS[relatedType]
  if (!path) return null
  return { path, query: hasId ? { highlight: String(relatedId) } : undefined }
}

async function loadNotifications() {
  loading.value = true
  errorMessage.value = ''
  try {
    const data = await fetchMyNotifications({ page: page.value, size: size.value })
    records.value = Array.isArray(data?.records) ? data.records : []
    total.value = Number(data?.total ?? 0)
    current.value = Number(data?.current ?? page.value)
    size.value = Number(data?.size ?? size.value)
    await refreshUnreadCount()
  } catch (err) {
    errorMessage.value = err.message || '加载通知列表失败'
  } finally {
    loading.value = false
  }
}

// 返回值表示该通知是否已为已读，用于决定能否继续跳转
async function handleMarkRead(item) {
  if (!item) return false
  if (item.isRead) return true
  if (markingId.value === item.id || markingAll.value) return false
  errorMessage.value = ''
  feedbackMessage.value = ''
  markingId.value = item.id
  try {
    await markNotificationRead(item.id)
    item.isRead = true
    await refreshUnreadCount()
  } catch (err) {
    errorMessage.value = err.message || '标记已读失败'
  } finally {
    markingId.value = null
  }
  return Boolean(item.isRead)
}

async function handleOpen(item) {
  const target = getRelatedRoute(item)
  const isRead = await handleMarkRead(item)
  if (isRead && target) router.push(target)
}

async function handleMarkAllRead() {
  if (markingAll.value || !hasUnread.value) return
  errorMessage.value = ''
  feedbackMessage.value = ''
  markingAll.value = true
  try {
    const unreadInView = records.value.filter((item) => !item.isRead)
    if (unreadInView.length > 0) {
      await Promise.allSettled(unreadInView.map((item) => markNotificationRead(item.id)))
      unreadInView.forEach((item) => {
        item.isRead = true
      })
    }

    let remaining = await refreshUnreadCount()
    if (remaining > 0) {
      let scanPage = 1
      let maxScanPages = 1
      while (scanPage <= maxScanPages && remaining > 0) {
        const res = await fetchMyNotifications({ page: scanPage, size: 100 })
        const list = Array.isArray(res?.records) ? res.records : []
        const resTotal = Number(res?.total ?? 0)
        maxScanPages = Math.min(20, Math.max(1, Math.ceil(resTotal / 100)))
        const unreadBatch = list.filter((item) => !item.isRead)
        if (unreadBatch.length > 0) {
          await Promise.allSettled(unreadBatch.map((item) => markNotificationRead(item.id)))
          remaining = await refreshUnreadCount()
        }
        if (list.length === 0) break
        scanPage += 1
      }
    }

    await loadNotifications()
    feedbackMessage.value = '已将通知全部标为已读'
  } catch (err) {
    errorMessage.value = err.message || '全部标为已读失败'
  } finally {
    markingAll.value = false
  }
}

function changePage(nextPage) {
  if (nextPage < 1 || nextPage > totalPages.value) return
  page.value = nextPage
  loadNotifications()
}

onMounted(loadNotifications)
</script>
