<template>
  <section>
    <div class="page-header">
      <div>
        <h1 class="page-title">我的议价</h1>
        <p class="page-subtitle">管理我发出的出价申请与收到的买家议价请求</p>
      </div>
      <button type="button" class="btn btn-outline" :disabled="loading" @click="loadBargains">
        刷新列表
      </button>
    </div>

    <div class="tab-bar" role="tablist" aria-label="议价分类">
      <button
        type="button"
        role="tab"
        :aria-selected="activeTab === 'sent'"
        class="tab-btn"
        :class="{ active: activeTab === 'sent' }"
        @click="switchTab('sent')"
      >
        我发出
      </button>
      <button
        type="button"
        role="tab"
        :aria-selected="activeTab === 'received'"
        class="tab-btn"
        :class="{ active: activeTab === 'received' }"
        @click="switchTab('received')"
      >
        我收到
      </button>
    </div>

    <div v-if="feedbackMessage" class="alert alert-success">{{ feedbackMessage }}</div>
    <div v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</div>

    <div v-if="loading" class="card empty-state">正在加载议价列表...</div>

    <div v-else-if="items.length === 0" class="card empty-state">
      <p style="margin: 0 0 12px;">
        {{ activeTab === 'sent' ? '暂无发出的议价记录' : '暂无收到的议价记录' }}
      </p>
      <RouterLink to="/products" class="btn btn-primary">去商品广场看看</RouterLink>
    </div>

    <div v-else class="record-list">
      <article v-for="bargain in items" :key="bargain.id" class="card record-item">
        <div class="record-main">
          <div class="record-info">
            <div class="record-badges">
              <span class="badge" :class="bargainStatusClass(bargain.status)">
                {{ formatBargainStatus(bargain.status) }}
              </span>
              <span class="stock-text">议价 #{{ bargain.id }}</span>
              <span class="stock-text">
                {{ activeTab === 'sent' ? `卖家 ID：${bargain.sellerId}` : `买家 ID：${bargain.buyerId}` }}
              </span>
            </div>

            <RouterLink :to="`/products/${bargain.productId}`" class="product-title">
              {{ formatProductTitle(productTitleMap, bargain.productId) }}
            </RouterLink>

            <div class="record-meta">
              <span class="price-text">{{ formatPrice(bargain.offerPrice) }}</span>
              <span class="stock-text">出价时间：{{ formatDateTime(bargain.createdAt) }}</span>
              <span v-if="bargain.status === 'ACCEPTED' && bargain.orderId" class="related-order">
                关联订单：#{{ bargain.orderId }}
                <RouterLink
                  :to="activeTab === 'received' ? '/orders?tab=sold' : '/orders'"
                  class="related-order-link"
                >
                  查看订单
                </RouterLink>
              </span>
            </div>
          </div>

          <div class="record-actions">
            <RouterLink :to="`/products/${bargain.productId}`" class="btn btn-outline btn-sm">
              查看商品
            </RouterLink>

            <template v-if="canHandle(bargain)">
              <button
                type="button"
                class="btn btn-success btn-sm"
                :disabled="busyBargainId === bargain.id"
                @click="handleAccept(bargain)"
              >
                {{ busyBargainId === bargain.id ? '处理中...' : '接受议价' }}
              </button>
              <button
                type="button"
                class="btn btn-danger btn-sm"
                :disabled="busyBargainId === bargain.id"
                @click="handleReject(bargain)"
              >
                {{ busyBargainId === bargain.id ? '处理中...' : '拒绝议价' }}
              </button>
            </template>
          </div>
        </div>
      </article>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import {
  acceptBargain,
  fetchReceivedBargains,
  fetchSentBargains,
  rejectBargain
} from '../api/bargains'
import {
  bargainStatusClass,
  formatBargainStatus,
  formatDateTime,
  formatPrice
} from '../utils/format'
import { formatProductTitle, resolveProductTitles } from '../utils/productLookup'
import { getUser } from '../utils/storage'

const route = useRoute()
const currentUser = getUser()
const currentUserId = computed(() => currentUser?.userId ?? currentUser?.id ?? null)

const activeTab = ref(route.query.tab === 'received' ? 'received' : 'sent')
const items = ref([])
const productTitleMap = ref({})
const loading = ref(false)
const busyBargainId = ref(null)
const errorMessage = ref('')
const feedbackMessage = ref('')

function canHandle(bargain) {
  return (
    activeTab.value === 'received' &&
    bargain?.status === 'PENDING' &&
    (currentUserId.value == null || Number(bargain?.sellerId) === Number(currentUserId.value))
  )
}

async function loadBargains() {
  loading.value = true
  errorMessage.value = ''
  try {
    const fetcher = activeTab.value === 'received' ? fetchReceivedBargains : fetchSentBargains
    const data = await fetcher()
    const list = Array.isArray(data) ? data : []
    items.value = list
    productTitleMap.value = await resolveProductTitles(list, productTitleMap.value)
  } catch (err) {
    errorMessage.value = err.message || '加载议价列表失败'
  } finally {
    loading.value = false
  }
}

function switchTab(tab) {
  if (activeTab.value === tab) return
  activeTab.value = tab
  feedbackMessage.value = ''
  errorMessage.value = ''
  loadBargains()
}

async function handleAccept(bargain) {
  errorMessage.value = ''
  feedbackMessage.value = ''
  busyBargainId.value = bargain.id
  try {
    const updated = await acceptBargain(bargain.id)
    const orderNote = updated?.orderId ? `，已生成关联订单 #${updated.orderId}` : ''
    feedbackMessage.value = `已接受议价 #${bargain.id}${orderNote}`
    await loadBargains()
  } catch (err) {
    errorMessage.value = err.message || '接受议价失败'
  } finally {
    busyBargainId.value = null
  }
}

async function handleReject(bargain) {
  errorMessage.value = ''
  feedbackMessage.value = ''
  busyBargainId.value = bargain.id
  try {
    await rejectBargain(bargain.id)
    feedbackMessage.value = `已拒绝议价 #${bargain.id}`
    await loadBargains()
  } catch (err) {
    errorMessage.value = err.message || '拒绝议价失败'
  } finally {
    busyBargainId.value = null
  }
}

onMounted(loadBargains)
</script>
