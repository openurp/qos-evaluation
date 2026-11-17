import { createApp, type App as VueApp } from 'vue'
import 'tdesign-vue-next/es/style/index.css'
import '@beangle/bui-vue/styles/data-grid.css'
import '@beangle/bui-vue/styles/query-form.css'
import '@beangle/bui-vue/styles/workbench.css'
import '@beangle/bui-vue/styles/underline-tabs.css'
import '@openurp/sdk-vue/dist/index.css'
import '@beangle/ems-app/dist/index.css'
import { registerWujieApp } from '@beangle/ems-app'
import {
  Button,
  Checkbox,
  EnhancedTable,
  InputNumber,
  Loading,
  Option,
  Popup,
  Select,
  Table,
} from 'tdesign-vue-next'
import { initializeAuth } from '@/auth'
import { loadRuntimeConfig } from '@/config'
import { initializePermissions } from '@/permissions'
import App from './App.vue'
import router from './router'
import './styles.css'
import './styles/legacy.css'

let app: VueApp<Element> | null = null

function registerBeangleUiComponents(instance: VueApp<Element>) {
  instance.component('TButton', Button)
  instance.component('TCheckbox', Checkbox)
  instance.component('TEnhancedTable', EnhancedTable)
  instance.component('TInputNumber', InputNumber)
  instance.component('TLoading', Loading)
  instance.component('TOption', Option)
  instance.component('TPopup', Popup)
  instance.component('TSelect', Select)
  instance.component('TTable', Table)
}

async function mount() {
  if (app) return
  // 先取运行时配置（EMS/CAS 地址），再据此初始化登录态，最后拉取平台下发的权限。
  await loadRuntimeConfig()
  await initializeAuth()
  await initializePermissions()
  app = createApp(App)
  app.use(router)
  registerBeangleUiComponents(app)
  app.mount('#app')
}

function unmount() {
  app?.unmount()
  app = null
}

registerWujieApp({ mount, unmount })
