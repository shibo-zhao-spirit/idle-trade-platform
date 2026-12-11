<template>
  <section>
    <div class="page-header">
      <div>
        <h1 class="page-title">商品广场</h1>
        <p class="page-subtitle">浏览在售二手闲置好物</p>
      </div>
      <RouterLink to="/publish" class="btn btn-primary">+ 发布闲置</RouterLink>
    </div>

    <div class="filter-bar">
      <button
        type="button"
        class="filter-chip"
        :class="{ active: activeCategory === '' }"
        @click="selectCategory('')"
      >
        全部
      </button>
      <button
        v-for="cat in PRESET_CATEGORIES"
        :key="cat"
        type="button"
        class="filter-chip"
        :class="{ active: activeCategory === cat }"
        @click="selectCategory(cat)"
      >
        {{ cat }}
      </button>

      <form class="custom-filter-form" @submit.prevent="applyCustomCategory">
        <input
          v-model.trim="customCategory"
          class="form-input"
          type="text"
          maxlength="80"
          placeholder="其他分类筛选"
          aria-label="自定义分类筛选"
        />
        <button type="submit" class="btn btn-outline btn-sm">筛选</button>
        <button
          v-if="customCategory || isCustomCategoryActive"
          type="button"
          class="btn btn-outline btn-sm"
          @click="clearCustomCategory"
        >
          清除
        </button>
      </form>
    </div>

    <div v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</div>

    <div v-if="loading" class="card empty-state">正在加载商品列表...</div>

    <div v-else-if="records.length === 0" class="card empty-state">
      <p style="margin: 0 0 12px;">
        {{ activeCategory ? `分类「${activeCategory}」下暂无在售商品` : '暂无在售商品' }}
      </p>
      <div style="display: flex; justify-content: center; gap: 10px; flex-wrap: wrap;">
        <button
          v-if="activeCategory"
          type="button"
          class="btn btn-outline"
          @click="selectCategory('')"
        >
          查看全部商品
        </button>
        <RouterLink to="/publish" class="btn btn-primary">去发布第一件商品</RouterLink>
      </div>
    </div>

    <template v-else>
      <div class="product-grid">
        <RouterLink
          v-for="item in records"
          :key="item.id"
          :to="`/products/${item.id}`"
          class="product-card"
          :style="getCategoryStyle(item.category)"
        >
          <div class="product-card-top">
            <span class="badge badge-category">
              <span class="category-icon" aria-hidden="true">{{ getCategoryMeta(item.category).icon }}</span>
              {{ item.category }}
            </span>
            <span class="badge" :class="statusClass(item.status)">
              {{ formatStatus(item.status) }}
            </span>
          </div>

          <h2 class="product-title">{{ item.title }}</h2>
          <p class="product-desc">{{ item.description }}</p>

          <div class="product-card-bottom">
            <span class="price-text">{{ formatPrice(item.price) }}</span>
            <span class="stock-text">库存 {{ item.stock }}</span>
          </div>
        </RouterLink>
      </div>

      <div v-if="totalPages > 1" class="pagination">
        <button
          type="button"
          class="btn btn-outline btn-sm"
          :disabled="page <= 1"
          @click="changePage(page - 1)"
        >
          上一页
        </button>
        <span class="pagination-info">
          第 {{ current }} / {{ totalPages }} 页（共 {{ total }} 件）
        </span>
        <button
          type="button"
          class="btn btn-outline btn-sm"
          :disabled="page >= totalPages"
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
import { fetchProducts } from '../api/products'
import { PRESET_CATEGORIES, getCategoryMeta, getCategoryStyle } from '../utils/categories'
import { formatPrice, formatStatus, statusClass } from '../utils/format'

const records = ref([])
const total = ref(0)
const current = ref(1)
const size = ref(20)
const page = ref(1)
const activeCategory = ref('')
const customCategory = ref('')
const loading = ref(false)
const errorMessage = ref('')

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size.value)))
const isCustomCategoryActive = computed(
  () => Boolean(activeCategory.value && !PRESET_CATEGORIES.includes(activeCategory.value))
)

async function loadProducts() {
  loading.value = true
  errorMessage.value = ''
  try {
    const data = await fetchProducts({
      page: page.value,
      size: size.value,
      category: activeCategory.value
    })
    records.value = Array.isArray(data?.records) ? data.records : []
    total.value = Number(data?.total ?? 0)
    current.value = Number(data?.current ?? page.value)
    size.value = Number(data?.size ?? size.value)
  } catch (err) {
    errorMessage.value = err.message || '加载商品列表失败'
  } finally {
    loading.value = false
  }
}

function selectCategory(category) {
  activeCategory.value = category
  customCategory.value = category && !PRESET_CATEGORIES.includes(category) ? category : ''
  page.value = 1
  loadProducts()
}

function applyCustomCategory() {
  activeCategory.value = customCategory.value
  page.value = 1
  loadProducts()
}

function clearCustomCategory() {
  customCategory.value = ''
  if (activeCategory.value) {
    activeCategory.value = ''
    page.value = 1
    loadProducts()
  }
}

function changePage(nextPage) {
  if (nextPage < 1 || nextPage > totalPages.value) return
  page.value = nextPage
  loadProducts()
}

onMounted(loadProducts)
</script>
