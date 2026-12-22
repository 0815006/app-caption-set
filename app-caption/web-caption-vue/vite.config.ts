import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vitest/config'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 8088,
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8098',
        changeOrigin: true,
        // SSE 透传：禁用代理缓冲（http-proxy 默认流式转发，显式关闭压缩）
        configure: (proxy) => {
          proxy.on('proxyRes', (proxyRes) => {
            delete proxyRes.headers['content-encoding']
          })
        },
      },
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
  },
})
