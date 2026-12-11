<template>
  <section>
    <div class="page-header">
      <div>
        <h1 class="page-title">求购广场</h1>
        <p class="page-subtitle">发布求购需求，或浏览全部正在进行的求购信息</p>
      </div>
      <div style="display: flex; gap: 8px; flex-wrap: wrap;">
        <button type="button" class="btn btn-outline" :disabled="loading" @click="loadWantBuys">
          刷新列表
        </button>
        <button type="button" class="btn btn-primary" @click="togglePublishForm">
          {{ showPublishForm ? '收起发布' : '+ 发布求购' }}
        </button>
      </div>
    </div>

    <div v-if="feedbackMessage" class="alert alert-success">{{ feedbackMessage }}</div>

    <article v-if="showPublishForm" class="card" style="margin-bottom: 20px;">
      <h2 style="font-size: 17px; margin: 0 0 14px;">发布求购</h2>

      <div v-if="formError" class="alert alert-error">{{ formError }}</div>

      <form class="form-stack" @submit.prevent="handleCreate">
        <div class="form-field">
          <label class="form-label" for="want-buy-category">商品分类</label>
          <input
            id="want-buy-category"
            v-model.trim="form.category"
            class="form-input"
            type="text"
            maxlength="80"
            placeholder="请选择下方分类或输入自定义分类"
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
            <label class="form-label" for="want-buy-keywords">关键词</label>
            <input
              id="want-buy-keywords"
              v-model.trim="form.keywords"
              class="form-input"
              type="text"
              maxlength="500"
              placeholder="例如：iPad、高数教材、台灯"
              required
            />
          </div>

          <div class="form-field">
            <label class="form-label" for="want-buy-budget">心理预算（元）</label>
            <input
              id="want-buy-budget"
              v-model="form.budget"
              class="form-input"
              type="number"
              step="0.01"
              min="0.01"
              placeholder="例如：50.00"
              required
            />
          </div>
        </div>

        <div style="display: flex; gap: 10px; flex-wrap: wrap;">
          <button type="submit" class="btn btn-primary" :disabled="submitting">
            {{ submitting ? '发布中...' : '发布求购' }}
          </button>
          <button
            type="button"
            class="btn btn-outline"
            :disabled="submitting"
            @click="showPublishForm = false"
          >
            取消
          </button>
        </div>
      </form>
    </article>

    <div class="tab-bar" role="tablist" aria-label="求购列表分类">
      <button
        type="button"
        role="tab"
        :aria-selected="activeTab === 'all'"
        class="tab-btn"
        :class="{ active: activeTab === 'all' }"
        @click="switchTab('all')"
      >
        全部求购
      </button>
      <button
        type="button"
        role="tab"
        :aria-selected="activeTab === 'mine'"
        class="tab-btn"
        :class="{ active: activeTab === 'mine' }"
        @click="switchTab('mine')"
      >
        我的求购
      </button>
    </div>

    <template v-if="activeTab === 'all'">
      <div v-if="allError" class="alert alert-error">{{ allError }}</div>

      <div v-if="allLoading" class="card empty-state">正在加载全部求购列表...</div>

      <div v-else-if="allItems.length === 0" class="card empty-state">
        <p style="margin: 0;">暂无进行中的求购信息</p>
      </div>

      <template v-else>
        <div class="record-list">
          <article v-for="item in allItems" :key="item.id" class="card record-item">
            <div class="record-main">
              <div class="record-info">
                <div class="record-badges">
                  <span class="badge badge-category" :style="getCategoryStyle(item.category)">
                    <span class="category-icon" aria-hidden="true">{{ getCategoryMeta(item.category).icon }}</span>
                    {{ item.category }}
                  </span>
                  <span class="badge" :class="wantBuyStatusClass(item.status)">
                    {{ formatWantBuyStatus(item.status) }}
                  </span>
                  <span class="stock-text">求购 #{{ item.id }}</span>
                </div>

                <div class="product-title">关键词：{{ item.keywords }}</div>

                <div class="record-meta">
                  <span class="budget-text">预算 {{ formatPrice(item.budget) }}</span>
                  <span class="stock-text">发布时间：{{ formatDateTime(item.createdAt) }}</span>
                </div>
              </div>
            </div>
          </article>
        </div>

        <div v-if="allTotalPages > 1" class="pagination">
          <button
            type="button"
            class="btn btn-outline btn-sm"
            :disabled="allPage <= 1 || allLoading"
            @click="changeAllPage(allPage - 1)"
          >
            上一页
          </button>
          <span class="pagination-info">
            第 {{ allCurrent }} / {{ allTotalPages }} 页（共 {{ allTotal }} 条）
          </span>
          <button
            type="button"
            class="btn btn-outline btn-sm"
            :disabled="allPage >= allTotalPages || allLoading"
            @click="changeAllPage(allPage + 1)"
          >
            下一页
          </button>
        </div>
      </template>
    </template>

    <template v-else>
      <div v-if="myError" class="alert alert-error">{{ myError }}</div>

      <div v-if="myLoading" class="card empty-state">正在加载我的求购列表...</div>

      <div v-else-if="myItems.length === 0" class="card empty-state">
        <p style="margin: 0 0 12px;">暂无求购记录，点击按钮发布一条求购信息</p>
        <button type="button" class="btn btn-primary" @click="openPublishForm">+ 发布求购</button>
      </div>

      <div v-else class="record-list">
        <article v-for="item in myItems" :key="item.id" class="card record-item">
          <div class="record-main">
            <div class="record-info">
              <div class="record-badges">
                <span class="badge badge-category" :style="getCategoryStyle(item.category)">
                  <span class="category-icon" aria-hidden="true">{{ getCategoryMeta(item.category).icon }}</span>
                  {{ item.category }}
                </span>
                <span class="badge" :class="wantBuyStatusClass(item.status)">
                  {{ formatWantBuyStatus(item.status) }}
                </span>
                <span class="stock-text">求购 #{{ item.id }}</span>
              </div>

              <div class="product-title">关键词：{{ item.keywords }}</div>

              <div class="record-meta">
                <span class="budget-text">预算 {{ formatPrice(item.budget) }}</span>
                <span class="stock-text">发布时间：{{ formatDateTime(item.createdAt) }}</span>
              </div>
            </div>

            <div class="record-actions">
              <button
                v-if="item.status === 'OPEN'"
                type="button"
                class="btn btn-warning btn-sm"
                :disabled="closingId === item.id"
                @click="requestClose(item)"
              >
                {{ closingId === item.id ? '关闭中...' : '关闭求购' }}
              </button>
            </div>
          </div>
        </article>
      </div>
    </template>

    <ConfirmDialog
      :open="Boolean(pendingCloseItem)"
      title="确认关闭求购"
      :message="pendingCloseItem ? `确认关闭求购 #${pendingCloseItem.id}（关键词：${pendingCloseItem.keywords}）？关闭后将不再接收匹配提醒。` : ''"
      confirm-text="确认关闭"
      variant="warning"
      :busy="Boolean(pendingCloseItem && closingId === pendingCloseItem.id)"
      @confirm="confirmClose"
      @cancel="pendingCloseItem = null"
    />
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import ConfirmDialog from '../components/ConfirmDialog.vue'
import { closeWantBuy, createWantBuy, fetchMyWantBuys, fetchWantBuys } from '../api/wantBuys'
import { PRESET_CATEGORIES, getCategoryMeta, getCategoryStyle } from '../utils/categories'
import {
  formatDateTime,
  formatPrice,
  formatWantBuyStatus,
  wantBuyStatusClass
} from '../utils/format'

const form = reactive({
  category: PRESET_CATEGORIES[0],
  keywords: '',
  budget: ''
})

const activeTab = ref('all')

const allItems = ref([])
const allPage = ref(1)
const allSize = ref(20)
const allCurrent = ref(1)
const allTotal = ref(0)
const allLoading = ref(false)
const allError = ref('')

const myItems = ref([])
const myLoading = ref(false)
const myError = ref('')

const showPublishForm = ref(false)
const submitting = ref(false)
const closingId = ref(null)
const pendingCloseItem = ref(null)
const formError = ref('')
const feedbackMessage = ref('')

function togglePublishForm() {
  formError.value = ''
  showPublishForm.value = !showPublishForm.value
}

function openPublishForm() {
  formError.value = ''
  showPublishForm.value = true
}

const loading = computed(() => (activeTab.value === 'all' ? allLoading.value : myLoading.value))
const allTotalPages = computed(() => Math.max(1, Math.ceil(allTotal.value / allSize.value)))

async function loadAllWantBuys() {
  allLoading.value = true
  allError.value = ''
  try {
    const data = await fetchWantBuys({ page: allPage.value, size: allSize.value })
    allItems.value = Array.isArray(data?.records) ? data.records : []
    allTotal.value = Number(data?.total ?? 0)
    allCurrent.value = Number(data?.current ?? allPage.value)
    allSize.value = Number(data?.size ?? allSize.value)
  } catch (err) {
    allError.value = err.message || '加载全部求购列表失败'
  } finally {
    allLoading.value = false
  }
}

async function loadMyWantBuys() {
  myLoading.value = true
  myError.value = ''
  try {
    const data = await fetchMyWantBuys()
    myItems.value = Array.isArray(data) ? data : []
  } catch (err) {
    myError.value = err.message || '加载我的求购列表失败'
  } finally {
    myLoading.value = false
  }
}

async function loadWantBuys() {
  if (activeTab.value === 'all') {
    await loadAllWantBuys()
  } else {
    await loadMyWantBuys()
  }
}

function switchTab(tab) {
  if (activeTab.value === tab) return
  activeTab.value = tab
  feedbackMessage.value = ''
  loadWantBuys()
}

function changeAllPage(nextPage) {
  if (nextPage < 1 || nextPage > allTotalPages.value) return
  allPage.value = nextPage
  loadAllWantBuys()
}

async function handleCreate() {
  formError.value = ''
  allError.value = ''
  myError.value = ''
  feedbackMessage.value = ''

  const numericBudget = Number(form.budget)
  if (!form.category) {
    formError.value = '请选择或输入商品分类'
    return
  }
  if (!form.keywords) {
    formError.value = '请填写求购关键词'
    return
  }
  if (!Number.isFinite(numericBudget) || numericBudget < 0.01) {
    formError.value = '预算必须大于或等于 0.01 元'
    return
  }

  submitting.value = true
  try {
    const created = await createWantBuy({
      category: form.category,
      keywords: form.keywords,
      budget: Number(numericBudget.toFixed(2))
    })
    form.keywords = ''
    form.budget = ''
    showPublishForm.value = false
    feedbackMessage.value = `求购 #${created?.id ?? ''} 发布成功`
    allPage.value = 1
    await Promise.all([loadAllWantBuys(), loadMyWantBuys()])
  } catch (err) {
    formError.value = err.message || '发布求购失败'
  } finally {
    submitting.value = false
  }
}

function requestClose(item) {
  pendingCloseItem.value = item
}

async function confirmClose() {
  const item = pendingCloseItem.value
  if (!item) return
  await handleClose(item)
  pendingCloseItem.value = null
}

async function handleClose(item) {
  myError.value = ''
  feedbackMessage.value = ''
  closingId.value = item.id
  try {
    await closeWantBuy(item.id)
    item.status = 'CLOSED'
    feedbackMessage.value = `求购 #${item.id} 已关闭`
    await loadAllWantBuys()
  } catch (err) {
    myError.value = err.message || '关闭求购失败'
  } finally {
    closingId.value = null
  }
}

onMounted(() => {
  loadAllWantBuys()
  loadMyWantBuys()
})
</script>
