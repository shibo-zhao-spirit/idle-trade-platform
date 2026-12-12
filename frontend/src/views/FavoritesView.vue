<template>
  <section>
    <div class="page-header">
      <div>
        <h1 class="page-title">我的收藏</h1>
        <p class="page-subtitle">关注心仪商品，降价或下架时将在通知中收到提醒</p>
      </div>
      <button type="button" class="btn btn-outline" :disabled="loading" @click="loadFavorites">
        刷新列表
      </button>
    </div>

    <div v-if="feedbackMessage" class="alert alert-success">{{ feedbackMessage }}</div>
    <div v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</div>

    <div v-if="loading" class="card empty-state">正在加载收藏列表...</div>

    <div v-else-if="items.length === 0" class="card empty-state">
      <p style="margin: 0 0 12px;">暂无收藏商品</p>
      <RouterLink to="/products" class="btn btn-primary">去商品广场逛逛</RouterLink>
    </div>

    <div v-else class="record-list">
      <article
        v-for="item in items"
        :key="item.id"
        class="card record-item favorite-card"
        :class="{
          'is-sold-out': item.status === 'SOLD_OUT',
          'is-off-shelf': item.status === 'OFF_SHELF'
        }"
        :style="getCategoryStyle(item.category)"
      >
        <div class="record-main">
          <div class="product-row">
            <div class="product-media product-media--thumb">
              <img
                v-if="item.imageUrl && !brokenImages.has(item.imageUrl)"
                :src="item.imageUrl"
                :alt="item.title"
                loading="lazy"
                @error="brokenImages.add(item.imageUrl)"
              />
              <span v-else class="product-media-placeholder" aria-hidden="true">
                {{ getCategoryMeta(item.category).icon }}
              </span>
            </div>

            <div class="record-info product-row-info">
              <div class="record-badges">
                <span class="badge badge-category">
                  <span class="category-icon" aria-hidden="true">{{ getCategoryMeta(item.category).icon }}</span>
                  {{ item.category }}
                </span>
                <span class="badge" :class="statusClass(item.status)">
                  {{ formatStatus(item.status) }}
                </span>
                <span class="stock-text">库存 {{ item.stock }}</span>
              </div>

              <RouterLink :to="`/products/${item.id}`" class="product-title">
                {{ item.title }}
              </RouterLink>

              <p v-if="item.description" class="product-desc">{{ item.description }}</p>

              <div class="record-meta">
                <span class="price-text">{{ formatPrice(item.price) }}</span>
                <span class="stock-text">更新于 {{ formatDateTime(item.updatedAt || item.createdAt) }}</span>
              </div>
            </div>
          </div>

          <div class="record-actions">
            <RouterLink :to="`/products/${item.id}`" class="btn btn-outline btn-sm">
              查看详情
            </RouterLink>
            <button
              type="button"
              class="btn btn-danger btn-sm"
              :disabled="removingId === item.id"
              @click="handleRemove(item)"
            >
              {{ removingId === item.id ? '取消中...' : '取消收藏' }}
            </button>
          </div>
        </div>
      </article>
    </div>
  </section>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { fetchMyFavorites, removeFavorite } from '../api/favorites'
import { getCategoryMeta, getCategoryStyle } from '../utils/categories'
import { formatDateTime, formatPrice, formatStatus, statusClass } from '../utils/format'

const items = ref([])
const loading = ref(false)
const removingId = ref(null)
const errorMessage = ref('')
const feedbackMessage = ref('')
const brokenImages = reactive(new Set())

async function loadFavorites() {
  loading.value = true
  errorMessage.value = ''
  brokenImages.clear()
  try {
    const data = await fetchMyFavorites()
    items.value = Array.isArray(data) ? data : []
  } catch (err) {
    errorMessage.value = err.message || '加载收藏列表失败'
  } finally {
    loading.value = false
  }
}

async function handleRemove(item) {
  errorMessage.value = ''
  feedbackMessage.value = ''
  removingId.value = item.id
  try {
    await removeFavorite(item.id)
    items.value = items.value.filter((entry) => Number(entry.id) !== Number(item.id))
    feedbackMessage.value = `已取消收藏「${item.title}」`
  } catch (err) {
    errorMessage.value = err.message || '取消收藏失败'
  } finally {
    removingId.value = null
  }
}

onMounted(loadFavorites)
</script>
