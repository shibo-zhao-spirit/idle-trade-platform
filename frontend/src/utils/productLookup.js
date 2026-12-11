import { fetchProductDetail } from '../api/products'

/**
 * 按需逐个查询列表关联的商品标题，已缓存的 ID 不重复请求。
 */
export async function resolveProductTitles(items, existingMap = {}) {
  const nextMap = { ...existingMap }
  const uniqueIds = []

  for (const item of items) {
    const id = item?.productId
    if (id == null || nextMap[id] !== undefined) continue
    if (!uniqueIds.includes(id)) {
      uniqueIds.push(id)
    }
  }

  if (uniqueIds.length === 0) return nextMap

  const results = await Promise.allSettled(uniqueIds.map((id) => fetchProductDetail(id)))
  uniqueIds.forEach((id, index) => {
    const res = results[index]
    if (res.status === 'fulfilled' && res.value?.title) {
      nextMap[id] = res.value.title
    } else {
      nextMap[id] = ''
    }
  })

  return nextMap
}

export function formatProductTitle(productTitleMap, productId) {
  const title = productTitleMap?.[productId]
  return title || `商品 #${productId}`
}
