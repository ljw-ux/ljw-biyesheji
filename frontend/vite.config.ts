import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/ws': {
        target: 'http://localhost:8080',
        ws: true,
        changeOrigin: true,
      },
    },
  },
  build: {
    // element-plus/echarts/wangeditor 拆分后为独立缓存单元，单库体量超过默认 500KB 阈值属预期
    chunkSizeWarningLimit: 1100,
    rollupOptions: {
      output: {
        // 大依赖拆分独立 chunk，避免单文件超过 500KB
        manualChunks: {
          'element-plus': ['element-plus', '@element-plus/icons-vue'],
          echarts: ['echarts'],
          wangeditor: ['@wangeditor/editor', '@wangeditor/editor-for-vue'],
          vendor: ['vue', 'vue-router', 'pinia', 'axios'],
        },
      },
    },
  },
})
