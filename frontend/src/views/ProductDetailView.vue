<template>
  <section class="detail-card-wide" :class="{ 'has-action-bar': product && !isSeller }">
    <div style="margin-bottom: 14px; display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap;">
      <RouterLink to="/products" class="btn btn-outline btn-sm">← 返回商品广场</RouterLink>
      <RouterLink v-if="isSeller" to="/my-products" class="btn btn-outline btn-sm">
        前往我的商品管理
      </RouterLink>
    </div>

    <div v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</div>

    <div v-if="loading" class="card empty-state">正在加载商品详情...</div>

    <article v-else-if="product" class="card">
      <div class="detail-layout">
        <div class="detail-main">
          <div class="product-media product-media--detail" :style="getCategoryStyle(product.category)">
            <img
              v-if="product.imageUrl && !imageBroken"
              :src="product.imageUrl"
              :alt="product.title"
              @error="imageBroken = true"
            />
            <span v-else class="product-media-placeholder" aria-hidden="true">
              {{ getCategoryMeta(product.category).icon }}
            </span>
          </div>

          <div class="detail-header">
            <div>
              <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 8px; flex-wrap: wrap;">
                <span class="badge badge-category" :style="getCategoryStyle(product.category)">
                  <span class="category-icon" aria-hidden="true">{{ getCategoryMeta(product.category).icon }}</span>
                  {{ product.category }}
                </span>
                <span class="badge" :class="statusClass(product.status)">
                  {{ formatStatus(product.status) }}
                </span>
              </div>
              <h1 class="page-title">{{ product.title }}</h1>
            </div>
          </div>

          <div class="detail-price-row">
            <div class="detail-price">{{ formatPrice(product.price) }}</div>
            <button
              v-if="!isSeller"
              type="button"
              class="btn btn-outline btn-sm btn-favorite"
              :class="{ 'is-active': isFavorited }"
              :aria-pressed="isFavorited"
              :title="isFavorited ? '点击取消收藏' : '点击收藏该商品'"
              :disabled="favoriteLoading || favoriteBusy"
              @click="handleToggleFavorite"
            >
              {{
                favoriteLoading
                  ? '读取中...'
                  : favoriteBusy
                    ? '处理中...'
                    : isFavorited
                      ? '★ 已收藏'
                      : '☆ 收藏'
              }}
            </button>
          </div>

          <div>
            <h2 style="font-size: 16px; margin: 0 0 8px;">商品描述</h2>
            <div class="detail-desc">{{ product.description }}</div>
          </div>
        </div>

        <aside class="detail-sidebar">
          <div class="seller-box">
            <div class="seller-avatar" aria-hidden="true">{{ sellerAvatarText }}</div>
            <div class="seller-info">
              <div class="seller-name">{{ sellerDisplayName }}</div>
              <div class="seller-sub">
                <span v-if="hasSellerCreditScore" class="badge badge-on-sale">
                  信用分 {{ product.sellerCreditScore }}
                </span>
                <span>卖家 #{{ product.sellerId }}</span>
              </div>
            </div>
          </div>

          <div class="detail-meta">
            <div class="detail-meta-item">
              <span class="detail-meta-label">商品编号</span>
              <span class="detail-meta-value">#{{ product.id }}</span>
            </div>
            <div class="detail-meta-item">
              <span class="detail-meta-label">剩余库存</span>
              <span class="detail-meta-value">{{ product.stock }} 件</span>
            </div>
            <div class="detail-meta-item">
              <span class="detail-meta-label">发布时间</span>
              <span class="detail-meta-value">{{ formatDateTime(product.createdAt) }}</span>
            </div>
            <div class="detail-meta-item">
              <span class="detail-meta-label">更新时间</span>
              <span class="detail-meta-value">{{ formatDateTime(product.updatedAt) }}</span>
            </div>
          </div>

          <div v-if="!isSeller" class="detail-trade">
            <div v-if="actionError" class="alert alert-error">{{ actionError }}</div>
            <div v-if="favoriteSuccess" class="alert alert-success">
              {{ favoriteSuccess }}
              <RouterLink to="/favorites" style="font-weight: 600; text-decoration: underline; margin-left: 6px;">
                查看我的收藏
              </RouterLink>
            </div>
            <div v-if="bargainSuccess" class="alert alert-success">
              {{ bargainSuccess }}
              <RouterLink to="/bargains" style="font-weight: 600; text-decoration: underline; margin-left: 6px;">
                查看我的议价
              </RouterLink>
            </div>

            <p v-if="!canTrade" class="form-hint" style="margin: 0 0 12px;">
              当前商品非在售状态或库存不足，暂不可下单或发起议价。
            </p>

            <div class="form-stack detail-action-bar">
              <button
                type="button"
                class="btn btn-primary"
                style="width: 100%;"
                :disabled="!canTrade || ordering || bargaining"
                @click="handleCreateOrder"
              >
                {{ ordering ? '下单中...' : `立即下单（${formatPrice(product.price)}）` }}
              </button>

              <form class="bargain-form" @submit.prevent="handleCreateBargain">
                <label for="bargain-offer-price" class="sr-only">议价出价</label>
                <input
                  id="bargain-offer-price"
                  v-model="offerPrice"
                  class="form-input"
                  type="number"
                  step="0.01"
                  min="0.01"
                  placeholder="例如：50.00"
                  :disabled="!canTrade || ordering || bargaining"
                  required
                />
                <button
                  type="submit"
                  class="btn btn-outline"
                  :disabled="!canTrade || ordering || bargaining"
                >
                  {{ bargaining ? '提交中...' : '提交议价' }}
                </button>
              </form>
            </div>
          </div>
        </aside>
      </div>
    </article>
  </section>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch, watchEffect } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { createBargain } from '../api/bargains'
import { addFavorite, fetchMyFavorites, removeFavorite } from '../api/favorites'
import { createOrder } from '../api/orders'
import { fetchProductDetail } from '../api/products'
import { getCategoryMeta, getCategoryStyle } from '../utils/categories'
import { formatDateTime, formatPrice, formatStatus, statusClass } from '../utils/format'
import { getUser } from '../utils/storage'

const route = useRoute()
const router = useRouter()
const product = ref(null)
const imageBroken = ref(false)
const loading = ref(false)
const errorMessage = ref('')
const actionError = ref('')
const favoriteSuccess = ref('')
const bargainSuccess = ref('')
const ordering = ref(false)
const bargaining = ref(false)
const isFavorited = ref(false)
const favoriteLoading = ref(false)
const favoriteBusy = ref(false)
const offerPrice = ref('')
const currentUser = getUser()

const currentUserId = computed(() => currentUser?.userId ?? currentUser?.id ?? null)

const isSeller = computed(
  () =>
    Boolean(
      product.value &&
        currentUserId.value != null &&
        Number(product.value.sellerId) === Number(currentUserId.value)
    )
)

const canTrade = computed(
  () => Boolean(product.value && product.value.status === 'ON_SALE' && Number(product.value.stock) > 0)
)

const sellerDisplayName = computed(() => {
  const nickname = product.value?.sellerNickname
  if (nickname && String(nickname).trim()) {
    return String(nickname).trim()
  }
  return `卖家 #${product.value?.sellerId ?? ''}`
})

const sellerAvatarText = computed(() => {
  const nickname = product.value?.sellerNickname
  if (nickname && String(nickname).trim()) {
    return String(nickname).trim().slice(0, 1).toUpperCase()
  }
  return '校'
})

const hasSellerCreditScore = computed(
  () => product.value?.sellerCreditScore !== undefined && product.value?.sellerCreditScore !== null
)

async function loadFavoriteStatus(productId) {
  favoriteLoading.value = true
  try {
    const list = await fetchMyFavorites()
    isFavorited.value = Array.isArray(list)
      ? list.some((item) => Number(item.id) === Number(productId))
      : false
  } catch {
    isFavorited.value = false
  } finally {
    favoriteLoading.value = false
  }
}

async function loadDetail(id) {
  loading.value = true
  errorMessage.value = ''
  actionError.value = ''
  favoriteSuccess.value = ''
  bargainSuccess.value = ''
  offerPrice.value = ''
  isFavorited.value = false
  product.value = null
  imageBroken.value = false
  try {
    const detail = await fetchProductDetail(id)
    product.value = detail
    if (
      detail &&
      (currentUserId.value == null || Number(detail.sellerId) !== Number(currentUserId.value))
    ) {
      await loadFavoriteStatus(detail.id)
    }
  } catch (err) {
    errorMessage.value = err.message || '加载商品详情失败'
  } finally {
    loading.value = false
  }
}

async function handleToggleFavorite() {
  if (!product.value || isSeller.value) return
  actionError.value = ''
  favoriteSuccess.value = ''
  bargainSuccess.value = ''
  favoriteBusy.value = true
  try {
    if (isFavorited.value) {
      await removeFavorite(product.value.id)
      isFavorited.value = false
      favoriteSuccess.value = '已取消收藏该商品'
    } else {
      await addFavorite(product.value.id)
      isFavorited.value = true
      favoriteSuccess.value = '已加入收藏，降价或状态变化时将通知你'
    }
  } catch (err) {
    actionError.value = err.message || '收藏操作失败'
  } finally {
    favoriteBusy.value = false
  }
}

async function handleCreateOrder() {
  if (!product.value) return
  actionError.value = ''
  bargainSuccess.value = ''
  ordering.value = true
  try {
    const order = await createOrder(product.value.id)
    router.push({
      path: '/orders',
      query: order?.id ? { created: String(order.id) } : undefined
    })
  } catch (err) {
    actionError.value = err.message || '下单失败'
  } finally {
    ordering.value = false
  }
}

async function handleCreateBargain() {
  if (!product.value) return
  actionError.value = ''
  bargainSuccess.value = ''
  const parsedPrice = Number(offerPrice.value)
  if (!Number.isFinite(parsedPrice) || parsedPrice < 0.01) {
    actionError.value = '请输入有效的议价金额（至少 ¥0.01）'
    return
  }

  bargaining.value = true
  try {
    const created = await createBargain({
      productId: product.value.id,
      offerPrice: Number(parsedPrice.toFixed(2))
    })
    offerPrice.value = ''
    bargainSuccess.value = `已提交 ${formatPrice(created?.offerPrice ?? parsedPrice)} 的议价申请，等待卖家处理。`
  } catch (err) {
    actionError.value = err.message || '提交议价失败'
  } finally {
    bargaining.value = false
  }
}

// 手机端底部操作栏存在时，给 body 打标记，CSS 据此把客服 FAB 抬到栏上方避免遮挡
watchEffect(() => {
  document.body.classList.toggle(
    'detail-action-bar-page',
    Boolean(product.value && !isSeller.value)
  )
})

onUnmounted(() => {
  document.body.classList.remove('detail-action-bar-page')
})

onMounted(() => loadDetail(route.params.id))

watch(
  () => route.params.id,
  (nextId) => {
    if (nextId) loadDetail(nextId)
  }
)
</script>
