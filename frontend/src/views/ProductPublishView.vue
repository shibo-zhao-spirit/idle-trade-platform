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

      <div class="form-field">
        <span class="form-label">商品图片（选填）</span>
        <div class="image-upload">
          <div class="product-media" :style="getCategoryStyle(form.category)">
            <img
              v-if="previewUrl"
              :src="previewUrl"
              alt="待上传图片预览"
              @error="handlePreviewError"
            />
            <span v-else class="product-media-placeholder" aria-hidden="true">
              {{ getCategoryMeta(form.category).icon }}
            </span>
          </div>
          <div class="image-upload-actions">
            <label
              class="btn btn-outline btn-sm image-picker"
              :class="{ 'is-disabled': submitting }"
            >
              {{ imageFile ? '更换图片' : '选择图片' }}
              <input
                class="image-input"
                type="file"
                :accept="IMAGE_ACCEPT"
                :disabled="submitting"
                @change="handleImageChange"
              />
            </label>
            <button
              v-if="imageFile"
              type="button"
              class="btn btn-outline btn-sm"
              :disabled="submitting"
              @click="removeImage"
            >
              移除图片
            </button>
          </div>
        </div>
        <span class="form-hint">支持 JPG、PNG、WebP，不超过 5MB</span>
        <div v-if="imageError" class="alert alert-error" role="alert">{{ imageError }}</div>
      </div>

      <div style="display: flex; gap: 10px; flex-wrap: wrap;">
        <button type="submit" class="btn btn-primary" :disabled="submitting">
          {{ uploading ? '图片上传中...' : submitting ? '发布中...' : '确认发布' }}
        </button>
        <RouterLink to="/products" class="btn btn-outline">取消</RouterLink>
      </div>
    </form>
  </section>
</template>

<script setup>
import { onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { createProduct } from '../api/products'
import { IMAGE_ACCEPT, uploadProductImage, validateImageFile } from '../api/uploads'
import { PRESET_CATEGORIES, getCategoryMeta, getCategoryStyle } from '../utils/categories'

const router = useRouter()

const form = reactive({
  title: '',
  category: '数码电子',
  price: '',
  stock: 1,
  description: ''
})

const submitting = ref(false)
const uploading = ref(false)
const errorMessage = ref('')
const imageFile = ref(null)
const previewUrl = ref('')
const imageError = ref('')
// 已上传成功的地址：发布失败后重试时不重复上传
let uploadedUrl = ''


function removeImage() {
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = ''
  imageFile.value = null
  imageError.value = ''
  uploadedUrl = ''
}

function handleImageChange(event) {
  const file = event.target.files?.[0]
  event.target.value = '' // 允许再次选择同一文件
  if (!file) return

  const message = validateImageFile(file)
  if (message) {
    imageError.value = message
    return
  }

  removeImage()
  imageFile.value = file
  previewUrl.value = URL.createObjectURL(file)
}

function handlePreviewError() {
  removeImage()
  imageError.value = '无法读取该图片，请换一张'
}

async function handleSubmit() {
  if (submitting.value) return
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
    if (imageFile.value && !uploadedUrl) {
      uploading.value = true
      imageError.value = ''
      try {
        uploadedUrl = await uploadProductImage(imageFile.value)
      } catch (err) {
        imageError.value = `图片上传失败：${err.message}。已填内容会保留，可直接重试，或移除图片后发布。`
        return
      } finally {
        uploading.value = false
      }
    }

    const created = await createProduct({
      category: form.category,
      title: form.title,
      description: form.description,
      price: Number(numericPrice.toFixed(2)),
      stock: numericStock,
      imageUrl: uploadedUrl || null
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


onBeforeUnmount(() => {
  removeImage()
})
</script>

