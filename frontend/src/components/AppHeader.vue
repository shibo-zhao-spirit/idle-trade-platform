<template>
  <header class="site-header">
    <div class="header-inner">
      <RouterLink to="/products" class="brand">旧物新主</RouterLink>

      <nav v-if="user" class="nav-links" aria-label="主导航">
        <RouterLink to="/products" class="nav-link">商品广场</RouterLink>
        <RouterLink to="/publish" class="nav-link">发布商品</RouterLink>
        <RouterLink to="/my-products" class="nav-link">我的商品</RouterLink>
        <RouterLink to="/orders" class="nav-link">订单</RouterLink>
        <RouterLink to="/bargains" class="nav-link">议价</RouterLink>
        <RouterLink to="/want-buys" class="nav-link">求购</RouterLink>
        <RouterLink to="/favorites" class="nav-link">收藏</RouterLink>
        <RouterLink to="/notifications" class="nav-link nav-link-badge">
          通知
          <span v-if="unreadCount > 0" class="nav-badge" aria-label="未读通知数">
            {{ unreadCount > 99 ? '99+' : unreadCount }}
          </span>
        </RouterLink>
      </nav>

      <div class="header-user">
        <template v-if="user">
          <span class="user-pill">{{ user.nickname || user.username }}</span>
          <button type="button" class="btn btn-outline btn-sm" @click="handleLogout">退出登录</button>
        </template>
        <template v-else>
          <RouterLink to="/login" class="nav-link">登录</RouterLink>
          <RouterLink to="/register" class="btn btn-primary btn-sm">注册</RouterLink>
        </template>
      </div>
    </div>
  </header>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { refreshUnreadCount, resetUnreadCount, unreadCount } from '../utils/notificationBadge'
import { clearAuth, getUser } from '../utils/storage'

const route = useRoute()
const router = useRouter()
const user = ref(getUser())

function syncAuthAndUnread() {
  user.value = getUser()
  if (user.value) {
    refreshUnreadCount()
  } else {
    resetUnreadCount()
  }
}

onMounted(syncAuthAndUnread)

watch(
  () => route.fullPath,
  () => {
    syncAuthAndUnread()
  }
)

function handleLogout() {
  clearAuth()
  user.value = null
  resetUnreadCount()
  router.push('/login')
}
</script>
