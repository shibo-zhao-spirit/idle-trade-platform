<template>
  <section>
    <div class="page-header">
      <div>
        <h1 class="page-title">消息通知</h1>
        <p class="page-subtitle">求购匹配、收藏商品降价或状态变更提醒</p>
      </div>
      <button type="button" class="btn btn-outline" :disabled="loading" @click="loadNotifications">
        刷新列表
      </button>
    </div>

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
          :class="{ 'notification-unread': !item.isRead }"
          @click="handleMarkRead(item)"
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

              <h2 class="product-title">{{ item.title }}</h2>
              <p class="notification-content">{{ item.content }}</p>
            </div>

            <div class="record-actions">
              <button
                v-if="!item.isRead"
                type="button"
                class="btn btn-outline btn-sm"
                :disabled="markingId === item.id"
                @click.stop="handleMarkRead(item)"
              >
                {{ markingId === item.id ? '处理中...' : '标记已读' }}
              </button>
            </div>
          </div>
        </article>
      </div>

      <div class="pagination">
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
import { fetchMyNotifications, markNotificationRead } from '../api/notifications'
import { formatDateTime, formatNotificationType } from '../utils/format'
import { refreshUnreadCount } from '../utils/notificationBadge'

const records = ref([])
const page = ref(1)
const size = ref(20)
const current = ref(1)
const total = ref(0)
const loading = ref(false)
const markingId = ref(null)
const errorMessage = ref('')

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size.value)))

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

async function handleMarkRead(item) {
  if (!item || item.isRead || markingId.value === item.id) return
  errorMessage.value = ''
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
}

function changePage(nextPage) {
  if (nextPage < 1 || nextPage > totalPages.value) return
  page.value = nextPage
  loadNotifications()
}

onMounted(loadNotifications)
</script>
