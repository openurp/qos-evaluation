import { createApp, type App as VueApp } from 'vue'
import TDesign from 'tdesign-vue-next'
import 'tdesign-vue-next/es/style/index.css'
import '@beangle/bui-vue/styles/theme.css'
import '@beangle/bui-vue/styles/table.css'
import '@beangle/bui-vue/styles/data-grid.css'
import '@beangle/bui-vue/styles/query-form.css'
import '@beangle/bui-vue/styles/workbench.css'
import '@beangle/bui-vue/styles/underline-tabs.css'
import '@beangle/bui-vue/styles/form-grid.css'
import '@openurp/sdk-vue/dist/index.css'
import '@beangle/ems-app/dist/index.css'
import { registerWujieApp } from '@beangle/ems-app'
import { initializeAuth } from '@/auth'
import { loadRuntimeConfig } from '@/config'
import { initializePermissions } from '@/permissions'
import App from './App.vue'
import router from './router'
import './styles.css'

let app: VueApp<Element> | null = null

async function mount() {
  if (app) return
  // 先取运行时配置（EMS/CAS 地址），再据此初始化登录态，最后拉取平台下发的权限。
  await loadRuntimeConfig()
  await initializeAuth()
  await initializePermissions()
  app = createApp(App)
  // BUI DataGrid 在渲染阶段用 resolveComponent 取 t-table/t-button 等组件，
  // 只靠模板按需导入无法解析这些运行时组件，必须全局注册。
  app.use(TDesign)
  app.use(router)
  app.mount('#app')
}

function unmount() {
  app?.unmount()
  app = null
}

registerWujieApp({ mount, unmount })
