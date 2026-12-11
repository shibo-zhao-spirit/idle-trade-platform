<template>
  <section class="auth-wrapper card">
    <div class="page-header">
      <div>
        <h1 class="page-title">登录</h1>
        <p class="page-subtitle">登录后即可浏览、发布并管理闲置商品</p>
      </div>
    </div>

    <div v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</div>

    <form class="form-stack" @submit.prevent="handleSubmit">
      <div class="form-field">
        <label class="form-label" for="login-username">用户名</label>
        <input
          id="login-username"
          v-model.trim="form.username"
          class="form-input"
          type="text"
          autocomplete="username"
          placeholder="请输入用户名"
          required
        />
      </div>

      <div class="form-field">
        <label class="form-label" for="login-password">密码</label>
        <input
          id="login-password"
          v-model="form.password"
          class="form-input"
          type="password"
          autocomplete="current-password"
          placeholder="请输入密码"
          required
        />
      </div>

      <button type="submit" class="btn btn-primary" :disabled="submitting">
        {{ submitting ? '登录中...' : '登录' }}
      </button>
    </form>

    <div class="auth-footer">
      还没有账号？<RouterLink to="/register">立即注册</RouterLink>
    </div>
  </section>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { login } from '../api/auth'
import { setAuth } from '../utils/storage'

const route = useRoute()
const router = useRouter()

const form = reactive({
  username: '',
  password: ''
})

const submitting = ref(false)
const errorMessage = ref('')

async function handleSubmit() {
  errorMessage.value = ''
  if (!form.username || !form.password) {
    errorMessage.value = '请填写用户名和密码'
    return
  }

  submitting.value = true
  try {
    const data = await login({
      username: form.username,
      password: form.password
    })
    setAuth(data)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/products'
    router.replace(redirect)
  } catch (err) {
    errorMessage.value = err.message || '登录失败'
  } finally {
    submitting.value = false
  }
}
</script>
