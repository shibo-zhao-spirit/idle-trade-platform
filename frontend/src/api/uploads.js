import router from '../router'
import { clearAuth, getToken } from '../utils/storage'

const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp']
const IMAGE_MAX_SIZE = 5 * 1024 * 1024

export const IMAGE_ACCEPT = IMAGE_TYPES.join(',')

export function validateImageFile(file) {
  if (!IMAGE_TYPES.includes(file.type)) return '仅支持 JPG、PNG、WebP 格式的图片'
  if (file.size > IMAGE_MAX_SIZE) return '图片大小不能超过 5MB'
  return ''
}

export async function uploadProductImage(file) {
  const formData = new FormData()
  formData.append('file', file)
  const token = getToken()

  let response
  try {
    // 不设置 Content-Type，由浏览器自动带上 multipart boundary
    response = await fetch('/api/uploads/image', {
      method: 'POST',
      headers: token ? { Authorization: `Bearer ${token}` } : {},
      body: formData
    })
  } catch {
    throw new Error('网络异常，请检查网络后重试')
  }

  const payload = await response.json().catch(() => null)

  if (response.status === 401) {
    clearAuth()
    const { path, fullPath } = router.currentRoute.value
    if (path !== '/login' && path !== '/register') {
      router.replace({
        path: '/login',
        query: fullPath && fullPath !== '/' ? { redirect: fullPath } : undefined
      })
    }
    throw new Error(payload?.message || '登录状态已失效，请重新登录')
  }

  if (response.status === 413) {
    throw new Error(payload?.message || '图片大小超出服务器限制')
  }

  if (!response.ok || !payload?.success || !payload.data?.url) {
    throw new Error(payload?.message || `上传失败（${response.status}）`)
  }

  return payload.data.url
}
