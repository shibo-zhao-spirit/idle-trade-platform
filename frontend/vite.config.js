import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    proxy: {
      '/agent-api': {
        target: 'http://localhost:8090',
        rewrite: (path) => path.replace(/^\/agent-api/, ''),
      },
      '/trade-api': {
        target: 'http://localhost:8080',
        rewrite: (path) => path.replace(/^\/trade-api/, ''),
      },
    },
  },
})
