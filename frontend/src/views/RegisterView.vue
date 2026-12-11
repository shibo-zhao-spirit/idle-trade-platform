<template>
  <section class="auth-wrapper card">
    <div class="page-header">
      <div>
        <h1 class="page-title">注册账号</h1>
        <p class="page-subtitle">创建旧物新主账号</p>
      </div>
    </div>

    <div v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</div>

    <form class="form-stack" @submit.prevent="handleSubmit">
      <div class="form-field">
        <label class="form-label" for="reg-username">用户名</label>
        <input
          id="reg-username"
          v-model.trim="form.username"
          class="form-input"
          type="text"
          minlength="3"
          maxlength="50"
          autocomplete="username"
          placeholder="3-50 位字符"
          required
        />
      </div>

      <div class="form-field">
        <label class="form-label" for="reg-nickname">昵称</label>
        <input
          id="reg-nickname"
          v-model.trim="form.nickname"
          class="form-input"
          type="text"
          maxlength="80"
          placeholder="展示给其他同学的名称"
          required
        />
      </div>

      <div class="form-field">
        <label class="form-label" for="reg-password">密码</label>
        <input
          id="reg-password"
          v-model="form.password"
          class="form-input"
          type="password"
          minlength="8"
          maxlength="72"
          autocomplete="new-password"
          placeholder="8-72 位字符"
          required
        />
        <span class="form-hint">密码长度需在 8 到 72 个字符之间</span>
      </div>

      <button type="submit" class="btn btn-primary" :disabled="submitting">
        {{ submitting ? '注册中...' : '注册并登录' }}
      </button>
    </form>

    <div class="auth-footer">
      已有账号？<RouterLink to="/login">去登录</RouterLink>
    </div>
  </section>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { register } from '../api/auth'
import { setAuth } from '../utils/storage'

const router = useRouter()

const form = reactive({
  username: '',
  nickname: '',
  password: ''
})

const submitting = ref(false)
const errorMessage = ref('')

async function handleSubmit() {
  errorMessage.value = ''
  if (form.username.length < 3 || form.username.length > 50) {
    errorMessage.value = '用户名长度需为 3 到 50 个字符'
    return
  }
  if (!form.nickname) {
    errorMessage.value = '请填写昵称'
    return
  }
  if (form.password.length < 8 || form.password.length > 72) {
    errorMessage.value = '密码长度需为 8 到 72 个字符'
    return
  }

  submitting.value = true
  try {
    const data = await register({
      username: form.username,
      nickname: form.nickname,
      password: form.password
    })
    setAuth(data)
    router.replace('/products')
  } catch (err) {
    errorMessage.value = err.message || '注册失败'
  } finally {
    submitting.value = false
  }
}
</script>
