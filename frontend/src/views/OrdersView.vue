<template>
  <section>
    <div class="page-header">
      <div>
        <h1 class="page-title">我的订单</h1>
        <p class="page-subtitle">查看买入与卖出订单，支持待支付模拟支付与确认完成</p>
      </div>
      <button type="button" class="btn btn-outline" :disabled="loading" @click="loadOrders">
        刷新列表
      </button>
    </div>

    <div class="tab-bar" role="tablist" aria-label="订单分类">
      <button
        type="button"
        role="tab"
        :aria-selected="activeTab === 'mine'"
        class="tab-btn"
        :class="{ active: activeTab === 'mine' }"
        @click="switchTab('mine')"
      >
        我买入
      </button>
      <button
        type="button"
        role="tab"
        :aria-selected="activeTab === 'sold'"
        class="tab-btn"
        :class="{ active: activeTab === 'sold' }"
        @click="switchTab('sold')"
      >
        我卖出
      </button>
    </div>

    <div v-if="createdOrderId && activeTab === 'mine'" class="alert alert-success">
      订单 #{{ createdOrderId }} 创建成功，请及时完成模拟支付。
    </div>
    <div v-if="feedbackMessage" class="alert alert-success">{{ feedbackMessage }}</div>
    <div v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</div>

    <div v-if="loading" class="card empty-state">正在加载订单列表...</div>

    <div v-else-if="records.length === 0" class="card empty-state">
      <p style="margin: 0 0 12px;">
        {{ activeTab === 'mine' ? '暂无买入订单' : '暂无卖出订单' }}
      </p>
      <RouterLink to="/products" class="btn btn-primary">去商品广场逛逛</RouterLink>
    </div>

    <template v-else>
      <div class="record-list">
        <article v-for="order in records" :key="order.id" class="card record-item">
          <div class="record-main">
            <div class="record-info">
              <div class="record-badges">
                <span class="badge" :class="orderStatusClass(order.status)">
                  {{ formatOrderStatus(order.status) }}
                </span>
                <span class="stock-text">订单 #{{ order.id }}</span>
                <span class="stock-text">
                  {{ activeTab === 'mine' ? `卖家 ID：${order.sellerId}` : `买家 ID：${order.buyerId}` }}
                </span>
              </div>

              <RouterLink :to="`/products/${order.productId}`" class="product-title">
                {{ formatProductTitle(productTitleMap, order.productId) }}
              </RouterLink>

              <div class="record-meta">
                <span class="price-text">{{ formatPrice(order.dealPrice) }}</span>
                <span class="stock-text">创建时间：{{ formatDateTime(order.createdAt) }}</span>
                <span v-if="order.status === 'PENDING_PAYMENT' && order.timeoutAt" class="stock-text">
                  超时时间：{{ formatDateTime(order.timeoutAt) }}
                </span>
                <span v-if="order.paymentSerialNo" class="stock-text">
                  流水号：{{ order.paymentSerialNo }}
                </span>
              </div>
            </div>

            <div class="record-actions">
              <RouterLink :to="`/products/${order.productId}`" class="btn btn-outline btn-sm">
                查看商品
              </RouterLink>

              <button
                v-if="canPay(order)"
                type="button"
                class="btn btn-primary btn-sm"
                :disabled="busyOrderId === order.id"
                @click="handlePay(order)"
              >
                {{ busyOrderId === order.id && busyAction === 'pay' ? '支付中...' : '模拟支付' }}
              </button>

              <button
                v-if="canCancel(order)"
                type="button"
                class="btn btn-danger btn-sm"
                :disabled="busyOrderId === order.id"
                @click="requestOrderAction('cancel', order)"
              >
                {{ busyOrderId === order.id && busyAction === 'cancel' ? '取消中...' : '取消订单' }}
              </button>

              <button
                v-if="canComplete(order)"
                type="button"
                class="btn btn-success btn-sm"
                :disabled="busyOrderId === order.id"
                @click="requestOrderAction('complete', order)"
              >
                {{ busyOrderId === order.id && busyAction === 'complete' ? '处理中...' : '确认完成' }}
              </button>

              <button
                v-if="canReview(order)"
                type="button"
                class="btn btn-primary btn-sm"
                :disabled="reviewSubmittingId === order.id"
                @click="toggleReviewForm(order)"
              >
                {{ reviewingOrderId === order.id ? '收起评价' : '评价订单' }}
              </button>

              <span v-else-if="order.status === 'COMPLETED'" class="badge badge-default">
                已评价
              </span>
            </div>
          </div>

          <form
            v-if="reviewingOrderId === order.id"
            class="inline-review-form"
            @submit.prevent="submitReview(order)"
          >
            <div class="inline-review-row">
              <span class="form-label" style="margin: 0;">交易评分：</span>
              <div class="rating-group" role="radiogroup" :aria-label="`订单 ${order.id} 评分`">
                <button
                  v-for="score in [1, 2, 3, 4, 5]"
                  :key="score"
                  type="button"
                  class="rating-btn"
                  :class="{ active: reviewForm.score === score }"
                  :aria-pressed="reviewForm.score === score"
                  @click="reviewForm.score = score"
                >
                  ★ {{ score }} 分
                </button>
              </div>
            </div>

            <div class="form-field">
              <label :for="`review-content-${order.id}`" class="sr-only">评价内容</label>
              <textarea
                :id="`review-content-${order.id}`"
                v-model.trim="reviewForm.content"
                class="form-textarea"
                style="min-height: 76px;"
                maxlength="1000"
                placeholder="填写本次交易评价（选填，最多 1000 字）"
              />
            </div>

            <div class="inline-review-actions">
              <button
                type="submit"
                class="btn btn-primary btn-sm"
                :disabled="reviewSubmittingId === order.id"
              >
                {{ reviewSubmittingId === order.id ? '提交中...' : '提交评价' }}
              </button>
              <button
                type="button"
                class="btn btn-outline btn-sm"
                :disabled="reviewSubmittingId === order.id"
                @click="reviewingOrderId = null"
              >
                取消
              </button>
            </div>
          </form>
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

    <ConfirmDialog
      :open="Boolean(pendingOrderConfirm)"
      :title="pendingOrderConfirm?.action === 'cancel' ? '确认取消订单' : '确认完成订单'"
      :message="orderConfirmMessage"
      :confirm-text="pendingOrderConfirm?.action === 'cancel' ? '确认取消' : '确认完成'"
      :variant="pendingOrderConfirm?.action === 'cancel' ? 'danger' : 'success'"
      :busy="Boolean(pendingOrderConfirm && busyOrderId === pendingOrderConfirm.order.id)"
      @confirm="confirmOrderAction"
      @cancel="pendingOrderConfirm = null"
    />
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import ConfirmDialog from '../components/ConfirmDialog.vue'
import { cancelOrder, completeOrder, fetchMyOrders, fetchSoldOrders, payOrderCallback } from '../api/orders'
import { createReview } from '../api/reviews'
import { formatDateTime, formatOrderStatus, formatPrice, orderStatusClass } from '../utils/format'
import { formatProductTitle, resolveProductTitles } from '../utils/productLookup'
import { addReviewedOrderId, getReviewedOrderIds, getUser } from '../utils/storage'

const route = useRoute()
const currentUser = getUser()
const currentUserId = computed(() => currentUser?.userId ?? currentUser?.id ?? null)

const activeTab = ref(route.query.tab === 'sold' ? 'sold' : 'mine')
const records = ref([])
const productTitleMap = ref({})
const page = ref(1)
const size = ref(10)
const current = ref(1)
const total = ref(0)
const loading = ref(false)
const busyOrderId = ref(null)
const busyAction = ref('')
const reviewingOrderId = ref(null)
const reviewSubmittingId = ref(null)
const reviewedOrderIds = ref(getReviewedOrderIds())
const reviewForm = reactive({
  score: 5,
  content: ''
})
const errorMessage = ref('')
const feedbackMessage = ref('')
const pendingOrderConfirm = ref(null)

const createdOrderId = computed(() => (typeof route.query.created === 'string' ? route.query.created : ''))
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size.value)))
const orderConfirmMessage = computed(() => {
  if (!pendingOrderConfirm.value) return ''
  const { action, order } = pendingOrderConfirm.value
  const title = formatProductTitle(productTitleMap.value, order.productId)
  if (action === 'cancel') {
    return `确认取消订单 #${order.id}（${title}）？取消后需要重新下单。`
  }
  return `确认已完成订单 #${order.id}（${title}）？请确认已收到商品再操作。`
})

function isBuyer(order) {
  return currentUserId.value != null && Number(order?.buyerId) === Number(currentUserId.value)
}

function canPay(order) {
  return activeTab.value === 'mine' && order?.status === 'PENDING_PAYMENT' && isBuyer(order)
}

function canCancel(order) {
  return activeTab.value === 'mine' && order?.status === 'PENDING_PAYMENT' && isBuyer(order)
}

function canComplete(order) {
  return activeTab.value === 'mine' && order?.status === 'PAID' && isBuyer(order)
}

function canReview(order) {
  return (
    order?.status === 'COMPLETED' &&
    !reviewedOrderIds.value.includes(Number(order.id))
  )
}

function toggleReviewForm(order) {
  errorMessage.value = ''
  feedbackMessage.value = ''
  if (reviewingOrderId.value === order.id) {
    reviewingOrderId.value = null
    return
  }
  reviewingOrderId.value = order.id
  reviewForm.score = 5
  reviewForm.content = ''
}

async function submitReview(order) {
  errorMessage.value = ''
  feedbackMessage.value = ''
  if (!Number.isInteger(reviewForm.score) || reviewForm.score < 1 || reviewForm.score > 5) {
    errorMessage.value = '请选择 1 到 5 分的评分'
    return
  }

  reviewSubmittingId.value = order.id
  try {
    await createReview(order.id, {
      score: reviewForm.score,
      content: reviewForm.content
    })
    addReviewedOrderId(order.id)
    reviewedOrderIds.value = getReviewedOrderIds()
    reviewingOrderId.value = null
    feedbackMessage.value = `订单 #${order.id} 评价提交成功`
  } catch (err) {
    errorMessage.value = err.message || '提交评价失败'
  } finally {
    reviewSubmittingId.value = null
  }
}

async function loadOrders() {
  loading.value = true
  errorMessage.value = ''
  try {
    const fetcher = activeTab.value === 'sold' ? fetchSoldOrders : fetchMyOrders
    const data = await fetcher({ page: page.value, size: size.value })
    const list = Array.isArray(data?.records) ? data.records : []
    records.value = list
    total.value = Number(data?.total ?? 0)
    current.value = Number(data?.current ?? page.value)
    size.value = Number(data?.size ?? size.value)

    productTitleMap.value = await resolveProductTitles(list, productTitleMap.value)
  } catch (err) {
    errorMessage.value = err.message || '加载订单列表失败'
  } finally {
    loading.value = false
  }
}

function switchTab(tab) {
  if (activeTab.value === tab) return
  activeTab.value = tab
  page.value = 1
  reviewingOrderId.value = null
  feedbackMessage.value = ''
  errorMessage.value = ''
  loadOrders()
}

function changePage(nextPage) {
  if (nextPage < 1 || nextPage > totalPages.value) return
  page.value = nextPage
  loadOrders()
}

async function handlePay(order) {
  errorMessage.value = ''
  feedbackMessage.value = ''
  busyOrderId.value = order.id
  busyAction.value = 'pay'
  try {
    const serialNo = `SIM-${Date.now()}`
    await payOrderCallback({
      orderId: order.id,
      paymentSerialNo: serialNo,
      amount: order.dealPrice
    })
    feedbackMessage.value = `订单 #${order.id} 模拟支付成功（流水号：${serialNo}）`
    await loadOrders()
  } catch (err) {
    errorMessage.value = err.message || '模拟支付失败'
  } finally {
    busyOrderId.value = null
    busyAction.value = ''
  }
}

function requestOrderAction(action, order) {
  pendingOrderConfirm.value = { action, order }
}

async function confirmOrderAction() {
  if (!pendingOrderConfirm.value) return
  const { action, order } = pendingOrderConfirm.value
  if (action === 'cancel') {
    await handleCancel(order)
  } else {
    await handleComplete(order)
  }
  pendingOrderConfirm.value = null
}

async function handleCancel(order) {
  errorMessage.value = ''
  feedbackMessage.value = ''
  busyOrderId.value = order.id
  busyAction.value = 'cancel'
  try {
    await cancelOrder(order.id)
    feedbackMessage.value = `订单 #${order.id} 已取消`
    await loadOrders()
  } catch (err) {
    errorMessage.value = err.message || '取消订单失败'
  } finally {
    busyOrderId.value = null
    busyAction.value = ''
  }
}

async function handleComplete(order) {
  errorMessage.value = ''
  feedbackMessage.value = ''
  busyOrderId.value = order.id
  busyAction.value = 'complete'
  try {
    await completeOrder(order.id)
    feedbackMessage.value = `订单 #${order.id} 已确认完成`
    await loadOrders()
  } catch (err) {
    errorMessage.value = err.message || '确认完成失败'
  } finally {
    busyOrderId.value = null
    busyAction.value = ''
  }
}

onMounted(loadOrders)
</script>
