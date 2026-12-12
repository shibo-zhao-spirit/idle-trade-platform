<template>
  <section>
    <div class="page-header">
      <div>
        <h1 class="page-title">我的商品</h1>
        <p class="page-subtitle">查看并管理我发布的闲置商品，支持改价与上下架</p>
      </div>
      <div style="display: flex; gap: 8px; flex-wrap: wrap;">
        <button type="button" class="btn btn-outline" :disabled="loading" @click="loadMyProducts">
          刷新列表
        </button>
        <RouterLink to="/publish" class="btn btn-primary">+ 发布新商品</RouterLink>
      </div>
    </div>

    <div v-if="createdId" class="alert alert-success">
      商品 #{{ createdId }} 发布成功。
    </div>
    <div v-if="feedbackMessage" class="alert alert-success">{{ feedbackMessage }}</div>
    <div v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</div>

    <div v-if="loading" class="card empty-state">正在加载我的商品...</div>

    <div v-else-if="records.length === 0" class="card empty-state">
      <p style="margin: 0 0 12px;">你还没有发布过闲置商品</p>
      <RouterLink to="/publish" class="btn btn-primary">去发布商品</RouterLink>
    </div>

    <template v-else>
      <div class="my-product-list">
        <article v-for="product in records" :key="product.id" class="card my-product-item">
          <div class="my-product-main">
            <div class="product-row">
              <div class="product-media product-media--thumb" :style="getCategoryStyle(product.category)">
                <img
                  v-if="product.imageUrl && !brokenImages.has(product.imageUrl)"
                  :src="product.imageUrl"
                  :alt="product.title"
                  loading="lazy"
                  @error="brokenImages.add(product.imageUrl)"
                />
                <span v-else class="product-media-placeholder" aria-hidden="true">
                  {{ getCategoryMeta(product.category).icon }}
                </span>
              </div>

              <div class="product-row-info">
                <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap; margin-bottom: 6px;">
                  <span class="badge badge-category" :style="getCategoryStyle(product.category)">
                    <span class="category-icon" aria-hidden="true">{{ getCategoryMeta(product.category).icon }}</span>
                    {{ product.category }}
                  </span>
                  <span class="badge" :class="statusClass(product.status)">
                    {{ formatStatus(product.status) }}
                  </span>
                  <span class="stock-text">库存 {{ product.stock }}</span>
                </div>

                <RouterLink :to="`/products/${product.id}`" class="product-title">
                  {{ product.title }}
                </RouterLink>

                <div style="margin-top: 6px; display: flex; align-items: baseline; gap: 12px; flex-wrap: wrap;">
                  <span class="price-text">{{ formatPrice(product.price) }}</span>
                  <span class="stock-text">更新于 {{ formatDateTime(product.updatedAt) }}</span>
                </div>
              </div>
            </div>

            <div class="my-product-actions">
              <RouterLink :to="`/products/${product.id}`" class="btn btn-outline btn-sm">
                查看详情
              </RouterLink>

              <button
                type="button"
                class="btn btn-outline btn-sm"
                :disabled="busyId === product.id"
                @click="startEditPrice(product)"
              >
                {{ editingId === product.id ? '取消改价' : '改价' }}
              </button>

              <button
                v-if="product.status === 'ON_SALE'"
                type="button"
                class="btn btn-warning btn-sm"
                :disabled="busyId === product.id"
                @click="requestOffShelf(product)"
              >
                下架
              </button>

              <button
                v-else-if="product.status === 'OFF_SHELF'"
                type="button"
                class="btn btn-success btn-sm"
                :disabled="busyId === product.id || product.stock === 0"
                :title="product.stock === 0 ? '库存为 0 时无法直接上架' : ''"
                @click="toggleStatus(product, 'ON_SALE')"
              >
                上架
              </button>

              <span v-else class="stock-text">已售罄不可切换上下架</span>
            </div>
          </div>

          <form
            v-if="editingId === product.id"
            class="inline-price-editor"
            @submit.prevent="submitPriceUpdate(product)"
          >
            <label :for="`price-${product.id}`" class="form-label" style="margin: 0;">新价格（¥）</label>
            <input
              :id="`price-${product.id}`"
              v-model="editingPrice"
              class="form-input"
              type="number"
              step="0.01"
              min="0.01"
              required
            />
            <button type="submit" class="btn btn-primary btn-sm" :disabled="busyId === product.id">
              保存价格
            </button>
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
          第 {{ current }} / {{ totalPages }} 页（共 {{ total }} 件）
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
      :open="Boolean(pendingOffShelf)"
      title="确认下架商品"
      :message="pendingOffShelf ? `确认下架商品「${pendingOffShelf.title}」？下架后其他同学将无法下单或发起议价。` : ''"
      confirm-text="确认下架"
      variant="warning"
      :busy="Boolean(pendingOffShelf && busyId === pendingOffShelf.id)"
      @confirm="confirmOffShelf"
      @cancel="pendingOffShelf = null"
    />
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import ConfirmDialog from '../components/ConfirmDialog.vue'
import { fetchMyProducts, updateProduct, updateProductStatus } from '../api/products'
import { getCategoryMeta, getCategoryStyle } from '../utils/categories'
import { formatDateTime, formatPrice, formatStatus, statusClass } from '../utils/format'

const route = useRoute()

const records = ref([])
const page = ref(1)
const size = ref(20)
const current = ref(1)
const total = ref(0)
const loading = ref(false)
const busyId = ref(null)
const editingId = ref(null)
const editingPrice = ref('')
const errorMessage = ref('')
const feedbackMessage = ref('')
const pendingOffShelf = ref(null)
const brokenImages = reactive(new Set())

const createdId = computed(() => (typeof route.query.created === 'string' ? route.query.created : ''))
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size.value)))

async function loadMyProducts() {
  loading.value = true
  errorMessage.value = ''
  brokenImages.clear()
  try {
    const data = await fetchMyProducts({ page: page.value, size: size.value })
    records.value = Array.isArray(data?.records) ? data.records : []
    total.value = Number(data?.total ?? 0)
    current.value = Number(data?.current ?? page.value)
    size.value = Number(data?.size ?? size.value)
  } catch (err) {
    errorMessage.value = err.message || '加载我的商品失败'
  } finally {
    loading.value = false
  }
}

function changePage(nextPage) {
  if (nextPage < 1 || nextPage > totalPages.value) return
  page.value = nextPage
  loadMyProducts()
}

function startEditPrice(product) {
  feedbackMessage.value = ''
  errorMessage.value = ''
  if (editingId.value === product.id) {
    editingId.value = null
    editingPrice.value = ''
    return
  }
  editingId.value = product.id
  editingPrice.value = String(product.price)
}

async function submitPriceUpdate(product) {
  errorMessage.value = ''
  feedbackMessage.value = ''
  const nextPrice = Number(editingPrice.value)
  if (!Number.isFinite(nextPrice) || nextPrice < 0.01) {
    errorMessage.value = '价格必须大于或等于 0.01 元'
    return
  }

  busyId.value = product.id
  try {
    const updated = await updateProduct(product.id, {
      category: product.category,
      title: product.title,
      description: product.description,
      price: Number(nextPrice.toFixed(2)),
      stock: product.stock,
      imageUrl: product.imageUrl ?? null // 保留原图，避免改价时被清空
    })
    const index = records.value.findIndex((item) => item.id === product.id)
    if (index !== -1) records.value[index] = updated
    editingId.value = null
    editingPrice.value = ''
    feedbackMessage.value = `商品「${updated.title}」价格已更新为 ${formatPrice(updated.price)}`
  } catch (err) {
    errorMessage.value = err.message || '改价失败'
  } finally {
    busyId.value = null
  }
}

function requestOffShelf(product) {
  pendingOffShelf.value = product
}

async function confirmOffShelf() {
  const product = pendingOffShelf.value
  if (!product) return
  await toggleStatus(product, 'OFF_SHELF')
  pendingOffShelf.value = null
}

async function toggleStatus(product, nextStatus) {
  errorMessage.value = ''
  feedbackMessage.value = ''
  busyId.value = product.id
  try {
    const updated = await updateProductStatus(product.id, nextStatus)
    const index = records.value.findIndex((item) => item.id === product.id)
    if (index !== -1) records.value[index] = updated
    feedbackMessage.value = `商品「${updated.title}」已${nextStatus === 'ON_SALE' ? '上架' : '下架'}`
  } catch (err) {
    errorMessage.value = err.message || '状态更新失败'
  } finally {
    busyId.value = null
  }
}

onMounted(loadMyProducts)
</script>
