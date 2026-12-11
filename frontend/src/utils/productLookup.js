import { fetchProductDetail } from '../api/products'

function collectMissingIds(items, existingMap) {
  const uniqueIds = []
  for (const item of items) {
    const id = item?.productId
    if (id == null || existingMap[id] !== undefined) continue
    if (!uniqueIds.includes(id)) {
      uniqueIds.push(id)
    }
  }
  return uniqueIds
}

/**
 * 按需逐个查询列表关联的商品信息（标题与原价），已缓存的 ID 不重复请求。
 */
export async function resolveProductDetails(items, existingMap = {}) {
  const nextMap = { ...existingMap }
  const uniqueIds = collectMissingIds(items, nextMap)

  if (uniqueIds.length === 0) return nextMap

  const results = await Promise.allSettled(uniqueIds.map((id) => fetchProductDetail(id)))
  uniqueIds.forEach((id, index) => {
    const res = results[index]
    if (res.status === 'fulfilled' && res.value) {
      nextMap[id] = {
        title: res.value.title || '',
        price: res.value.price ?? null
      }
    } else {
      nextMap[id] = { title: '', price: null }
    }
  })

  return nextMap
}

/**
 * 按需逐个查询列表关联的商品标题，已缓存的 ID 不重复请求。
 */
export async function resolveProductTitles(items, existingMap = {}) {
  const seedInfoMap = {}
  for (const [id, title] of Object.entries(existingMap)) {
    seedInfoMap[id] = { title }
  }
  const detailMap = await resolveProductDetails(items, seedInfoMap)
  const nextMap = { ...existingMap }
  for (const [id, info] of Object.entries(detailMap)) {
    nextMap[id] = info?.title || ''
  }
  return nextMap
}

export function formatProductTitle(productMap, productId) {
  const entry = productMap?.[productId]
  const title = typeof entry === 'string' ? entry : entry?.title
  return title || `商品 #${productId}`
}

export function getProductOriginalPrice(productDetailMap, productId) {
  const entry = productDetailMap?.[productId]
  if (!entry || entry.price == null) return null
  const num = Number(entry.price)
  return Number.isFinite(num) ? num : null
}
