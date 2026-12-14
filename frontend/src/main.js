import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import { setUnauthorizedHandler } from './api/http'
import './styles/main.css'

setUnauthorizedHandler(() => router.replace('/login'))

createApp(App).use(router).mount('#app')
