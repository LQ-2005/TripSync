import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// The dev server proxies /api to the Open Liberty server so that the session cookie and the
// CSRF token behave exactly as they do behind Nginx in the deployment layout.
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: process.env.TRIPSYNC_API ?? 'http://localhost:9080',
        changeOrigin: false
      }
    }
  },
  build: {
    // Heavy libraries get their own chunks so a change in the application code does not
    // invalidate them and the first screen does not download the calendar or the charts.
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules/echarts') || id.includes('node_modules/zrender')) {
            return 'echarts'
          }
          if (id.includes('node_modules/@fullcalendar')) {
            return 'fullcalendar'
          }
          if (id.includes('node_modules/element-plus') || id.includes('node_modules/@element-plus')) {
            return 'element-plus'
          }
          if (id.includes('node_modules/')) {
            return 'vendor'
          }
          return undefined
        }
      }
    },
    chunkSizeWarningLimit: 700
  }
})
