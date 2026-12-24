import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { ElIcon } from 'element-plus/es/components/icon/index'
import 'element-plus/theme-chalk/base.css'
import 'element-plus/theme-chalk/el-icon.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import './shared/styles/tokens.css'
import './shared/styles/base.css'
import './shared/styles/shell.css'
import './shared/styles/document.css'
import App from './App.vue'
import { i18n } from './app/i18n'
import { router } from './app/router'

// Apply the stored theme before the first paint so the shell never flashes light.
try {
  if (localStorage.getItem('tripsync.theme') === 'dark') {
    document.documentElement.classList.add('dark')
  }
} catch {
  // Storage is optional.
}

const app = createApp(App)
app.use(createPinia())
app.use(router)
app.use(i18n)
// Element Plus is registered per component: the shell uses its icon wrapper and its theme
// variables, and a screen that needs a dialog or a picker imports it in its own module.
app.component('ElIcon', ElIcon)
app.mount('#app')
