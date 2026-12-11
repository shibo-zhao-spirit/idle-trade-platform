<template>
  <section class="detail-card card">
    <div class="page-header">
      <div>
        <h1 class="page-title">发布闲置商品</h1>
        <p class="page-subtitle">填写商品分类、价格与成色描述，快速发布闲置好物</p>
      </div>
    </div>

    <div v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</div>

    <form class="form-stack" @submit.prevent="handleSubmit">
      <div class="form-field">
        <label class="form-label" for="product-title">商品标题</label>
        <input
          id="product-title"
          v-model.trim="form.title"
          class="form-input"
          type="text"
          maxlength="150"
          placeholder="例如：九成新 iPad Air 5 64G"
          required
        />
      </div>

      <div class="form-field">
        <label class="form-label" for="product-category">商品分类</label>
        <input
          id="product-category"
          v-model.trim="form.category"
          class="form-input"
          type="text"
          maxlength="80"
          placeholder="请选择下方常用分类或直接输入"
          required
        />
        <div class="filter-bar" style="margin: 4px 0 0;">
          <button
            v-for="cat in PRESET_CATEGORIES"
            :key="cat"
            type="button"
            class="filter-chip"
            :class="{ active: form.category === cat }"
            @click="form.category = cat"
          >
            {{ cat }}
          </button>
        </div>
      </div>

      <div class="form-row">
        <div class="form-field">
          <label class="form-label" for="product-price">售价（元）</label>
          <input
            id="product-price"
            v-model="form.price"
            class="form-input"
            type="number"
            step="0.01"
            min="0.01"
            placeholder="例如：50.00"
            required
          />
        </div>

        <div class="form-field">
          <label class="form-label" for="product-stock">库存数量</label>
          <input
            id="product-stock"
            v-model.number="form.stock"
            class="form-input"
            type="number"
            step="1"
            min="0"
            max="100000"
            required
          />
          <span class="form-hint">库存为 0 时商品将自动标记为“已售罄”</span>
        </div>
      </div>

      <div class="form-field">
        <label class="form-label" for="product-desc">商品描述</label>
        <textarea
          id="product-desc"
          v-model.trim="form.description"
          class="form-textarea"
          placeholder="描述成色、购买时间、交易方式（如宿舍自提/校内面交）等"
          required
        />
      </div>

      <div style="display: flex; gap: 10px; flex-wrap: wrap;">
        <button type="submit" class="btn btn-primary" :disabled="submitting">
          {{ submitting ? '发布中...' : '确认发布' }}
        </button>
        <RouterLink to="/products" class="btn btn-outline">取消</RouterLink>
      </div>
    </form>
  </section>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { createProduct } from '../api/products'
import { PRESET_CATEGORIES } from '../utils/categories'

const router = useRouter()

const form = reactive({
  title: '',
  category: '数码电子',
  price: '',
  stock: 1,
  description: ''
})

const submitting = ref(false)
const errorMessage = ref('')

async function handleSubmit() {
  errorMessage.value = ''

  const numericPrice = Number(form.price)
  const numericStock = Number(form.stock)

  if (!form.title) {
    errorMessage.value = '请填写商品标题'
    return
  }
  if (!form.category) {
    errorMessage.value = '请填写商品分类'
    return
  }
  if (!Number.isFinite(numericPrice) || numericPrice < 0.01) {
    errorMessage.value = '价格必须大于或等于 0.01 元'
    return
  }
  if (!Number.isInteger(numericStock) || numericStock < 0 || numericStock > 100000) {
    errorMessage.value = '库存必须为 0 到 100000 的整数'
    return
  }
  if (!form.description) {
    errorMessage.value = '请填写商品描述'
    return
  }

  submitting.value = true
  try {
    const created = await createProduct({
      category: form.category,
      title: form.title,
      description: form.description,
      price: Number(numericPrice.toFixed(2)),
      stock: numericStock
    })
    router.push({
      path: '/my-products',
      query: { created: String(created.id) }
    })
  } catch (err) {
    errorMessage.value = err.message || '发布失败'
  } finally {
    submitting.value = false
  }
}
</script>
