export const OPEN_SELLER_ASSISTANT_EVENT = 'idle-trade:open-seller-assistant'
export const SELLER_DRAFT_EVENT = 'idle-trade:seller-draft'

const SUB_DRAFT_KEYS = ['draft', 'productDraft', 'generated', 'listing']
const TITLE_KEYS = ['title', 'productTitle']
const DESCRIPTION_KEYS = ['description', 'productDescription', 'desc']
const PRICE_KEYS = [
  'suggestedPrice',
  'recommendedPrice',
  'recommendPrice',
  'priceSuggestion',
  'suggested_price'
]
const NON_DRAFT_TOOLS = new Set([
  'query_my_orders',
  'query_product',
  'query_my_products',
  'cancel_order'
])
const PRICE_DRAFT_TOOLS = new Set(['price_reference', 'suggest_price'])

export function normalizeScene(scene) {
  return scene === 'seller' ? 'seller' : 'support'
}

export function filterSessionsByScene(list, scene) {
  if (!Array.isArray(list)) return []
  const target = normalizeScene(scene)
  return list.filter((item) => {
    if (item && typeof item.scene === 'string' && item.scene.trim()) {
      return item.scene.trim() === target
    }
    return target === 'support'
  })
}

function tryParseJson(value) {
  if (typeof value !== 'string') return value
  const trimmed = value.trim()
  if (!trimmed || (!trimmed.startsWith('{') && !trimmed.startsWith('['))) return value
  try {
    return JSON.parse(trimmed)
  } catch {
    return value
  }
}

function isPlainObject(value) {
  return value !== null && typeof value === 'object' && !Array.isArray(value)
}

function pickNonEmptyString(obj, keys) {
  for (const key of keys) {
    const val = obj[key]
    if (typeof val === 'string') {
      const trimmed = val.trim()
      if (trimmed) return trimmed
    }
  }
  return ''
}

function pickPositivePrice(obj, keys) {
  for (const key of keys) {
    const val = obj[key]
    if (
      val === null ||
      val === undefined ||
      val === '' ||
      typeof val === 'boolean' ||
      typeof val === 'object'
    ) {
      continue
    }
    const num = Number(typeof val === 'string' ? val.trim() : val)
    if (Number.isFinite(num) && num > 0) return num
  }
  return null
}

function pickFiniteNonNegative(obj, keys) {
  for (const key of keys) {
    const val = obj[key]
    if (
      val === null ||
      val === undefined ||
      val === '' ||
      typeof val === 'boolean' ||
      typeof val === 'object'
    ) {
      continue
    }
    const num = Number(typeof val === 'string' ? val.trim() : val)
    if (Number.isFinite(num) && num >= 0) return num
  }
  return null
}

function extractFromObject(obj, toolName = '') {
  if (!isPlainObject(obj)) return null
  const title = pickNonEmptyString(obj, TITLE_KEYS)
  const description = pickNonEmptyString(obj, DESCRIPTION_KEYS)
  const suggestedPrice = pickPositivePrice(obj, PRICE_KEYS)

  const hasTitle = Boolean(title)
  const hasDesc = Boolean(description)
  const hasPrice = suggestedPrice !== null
  const hasPriceSample =
    hasPrice &&
    (obj.sampleCount != null ||
      obj.medianPrice != null ||
      Array.isArray(obj.prices) ||
      PRICE_DRAFT_TOOLS.has(toolName))

  if (!((hasTitle && (hasDesc || hasPrice)) || (hasDesc && hasPrice) || hasPriceSample)) {
    return null
  }

  const draft = { title, description, suggestedPrice }
  const sampleCount = pickFiniteNonNegative(obj, ['sampleCount'])
  if (sampleCount !== null) draft.sampleCount = sampleCount
  else if (Array.isArray(obj.prices) && hasPriceSample) draft.sampleCount = obj.prices.length

  const medianPrice = pickPositivePrice(obj, ['medianPrice'])
  if (medianPrice !== null) draft.medianPrice = medianPrice

  const minPrice = pickPositivePrice(obj, ['minPrice'])
  if (minPrice !== null) draft.minPrice = minPrice

  const maxPrice = pickPositivePrice(obj, ['maxPrice'])
  if (maxPrice !== null) draft.maxPrice = maxPrice

  const priceNote = pickNonEmptyString(obj, ['priceNote'])
  if (priceNote) draft.priceNote = priceNote

  return draft
}

function normalizeToolName(value) {
  return typeof value === 'string' ? value.trim().toLowerCase() : ''
}

function collectWithSubDrafts(node, out, inheritedTool = '') {
  const parsed = tryParseJson(node)
  if (!isPlainObject(parsed)) return
  const toolName = normalizeToolName(parsed.tool) || inheritedTool
  if (toolName && NON_DRAFT_TOOLS.has(toolName)) return
  out.push({ obj: parsed, toolName })
  for (const key of SUB_DRAFT_KEYS) {
    const sub = tryParseJson(parsed[key])
    if (isPlainObject(sub)) out.push({ obj: sub, toolName })
  }
}

/**
 * Extract normalized seller product draft from SSE payloads or history toolResult.
 * Returns `{ title, description, suggestedPrice, ... }` or `null`.
 */
export function extractSellerDraft(payload) {
  if (payload == null) return null
  const root = tryParseJson(payload)
  if (!isPlainObject(root)) return null

  const rootTool = normalizeToolName(root.tool)
  if (rootTool && NON_DRAFT_TOOLS.has(rootTool)) return null

  const candidates = []
  collectWithSubDrafts(root, candidates, rootTool)

  if (root.result !== undefined) {
    collectWithSubDrafts(root.result, candidates, rootTool)
  }

  const toolResult = tryParseJson(root.toolResult)
  if (isPlainObject(toolResult)) {
    const trTool = normalizeToolName(toolResult.tool) || rootTool
    if (!trTool || !NON_DRAFT_TOOLS.has(trTool)) {
      collectWithSubDrafts(toolResult, candidates, trTool)
      if (toolResult.result !== undefined) {
        collectWithSubDrafts(toolResult.result, candidates, trTool)
      }
    }
  }

  for (const { obj, toolName } of candidates) {
    const draft = extractFromObject(obj, toolName)
    if (draft) return draft
  }
  return null
}

export function draftKey(draft) {
  if (!draft) return ''
  return JSON.stringify([
    draft.title || '',
    draft.description || '',
    draft.suggestedPrice ?? null,
    draft.priceNote || '',
    draft.sampleCount ?? null,
    draft.medianPrice ?? null,
    draft.minPrice ?? null,
    draft.maxPrice ?? null
  ])
}

export function isSameDraft(a, b) {
  return Boolean(a && b && draftKey(a) === draftKey(b))
}

/**
 * Classify a pending action as 'publish', 'cancel', or 'unknown'.
 * When explicit type/tool/summary keywords are absent, infer from scene ('seller' -> 'publish', 'support' -> 'cancel').
 */
export function getActionKind(action, scene) {
  if (!action || typeof action !== 'object') return 'unknown'
  const rawType = String(
    action.actionType || action.type || action.tool || action.kind || ''
  )
    .trim()
    .toLowerCase()

  if (rawType) {
    if (
      rawType.includes('publish') ||
      rawType.includes('create_product') ||
      rawType.includes('listing') ||
      rawType.includes('release') ||
      rawType.includes('发布')
    ) {
      return 'publish'
    }
    if (rawType.includes('cancel') || rawType.includes('取消')) {
      return 'cancel'
    }
  }

  const summary = String(action.summary || '')
  if (summary.includes('发布')) return 'publish'
  if (summary.includes('取消')) return 'cancel'

  if (scene === 'seller') return 'publish'
  if (scene === 'support') return 'cancel'
  return 'unknown'
}
