/// <reference types="vite/client" />

interface ImportMetaEnv {
  readonly VITE_API_BASE?: string
  readonly VITE_APP_BASE?: string
  readonly VITE_USE_MOCK?: string
  readonly VITE_CAS_BASE?: string
  readonly VITE_CAS_AUTH_LOGIN_URL?: string
  readonly VITE_CAS_LOGIN_URL?: string
  readonly VITE_CAS_LOGOUT_URL?: string
}

declare module '*.vue' {
  import type { DefineComponent } from 'vue'

  const component: DefineComponent<object, object, unknown>
  export default component
}
