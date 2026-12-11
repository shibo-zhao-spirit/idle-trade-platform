export const PRESET_CATEGORIES = [
  '数码电子',
  '教材书籍',
  '生活用品',
  '服饰鞋包',
  '运动户外',
  '文具办公',
  '其他闲置'
]

const CATEGORY_META_MAP = {
  数码电子: { icon: '💻', color: '#2563eb', bg: '#eff6ff' },
  教材书籍: { icon: '📚', color: '#059669', bg: '#ecfdf5' },
  生活用品: { icon: '🛋️', color: '#0891b2', bg: '#ecfeff' },
  服饰鞋包: { icon: '👕', color: '#7c3aed', bg: '#f5f3ff' },
  运动户外: { icon: '⚽', color: '#d97706', bg: '#fffbeb' },
  文具办公: { icon: '✏️', color: '#4f46e5', bg: '#eef2ff' },
  其他闲置: { icon: '📦', color: '#64748b', bg: '#f1f5f9' }
}

const DEFAULT_CATEGORY_META = {
  icon: '🏷️',
  color: '#64748b',
  bg: '#f1f5f9'
}

export function getCategoryMeta(category) {
  return CATEGORY_META_MAP[category] || DEFAULT_CATEGORY_META
}

export function getCategoryStyle(category) {
  const meta = getCategoryMeta(category)
  return {
    '--cat-color': meta.color,
    '--cat-bg': meta.bg
  }
}
