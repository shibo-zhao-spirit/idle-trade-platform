<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { login } from '../api/auth'

const router = useRouter()
const username = ref('')
const password = ref('')
const error = ref('')
const loading = ref(false)
const demos = ['demo1', 'demo2']

function fill(name) {
  username.value = name
  password.value = '123456'
  error.value = ''
}

async function submit() {
  if (loading.value) return
  if (!username.value.trim() || !password.value) {
    error.value = '请输入用户名和密码'
    return
  }
  loading.value = true
  error.value = ''
  try {
    await login(username.value.trim(), password.value)
    await router.replace('/')
  } catch (e) {
    error.value = e.status === 401 ? '用户名或密码错误' : e.message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="login">
    <form class="card login-card" @submit.prevent="submit">
      <h1>旧物新主 · 智能客服</h1>
      <label>用户名<input v-model="username" autocomplete="username" /></label>
      <label>密码<input v-model="password" type="password" autocomplete="current-password" /></label>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <button class="btn primary" :disabled="loading">{{ loading ? '登录中…' : '登录' }}</button>
      <p class="hint">演示账号（点击填充，密码 123456）</p>
      <div class="row">
        <button v-for="name in demos" :key="name" type="button" class="chip" @click="fill(name)">
          {{ name }}
        </button>
      </div>
    </form>
  </main>
</template>
