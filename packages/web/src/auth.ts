import { createEmsAuth, type EmsCurrentUser } from '@beangle/ems-app'
import type { Ref } from 'vue'
import { APP_BASE_PATH, getApiUrl, getCasAuthLoginUrl, getCasLoginUrl, getCasLogoutUrl } from '@/config'

/**
 * 登录态 / token 管理：通用逻辑（CAS 续期、URP_SID 回传、401 跳登录）在
 * `@beangle/ems-app` 的 `createEmsAuth` 中，这里只声明本应用的地址来源。
 */
const auth = createEmsAuth<EmsCurrentUser>({
  appBasePath: () => APP_BASE_PATH,
  casAuthLoginUrl: getCasAuthLoginUrl,
  casLoginUrl: getCasLoginUrl,
  casLogoutUrl: getCasLogoutUrl,
  logoutUrl: () => getApiUrl('/api/qos/evaluation/auth/logout'),
})

export type CurrentUser = EmsCurrentUser
export const currentUser = auth.currentUser as Ref<EmsCurrentUser | null>
export const authReady = auth.authReady as Ref<boolean>
export const sessionService = auth.sessionService
export const initializeAuth = auth.initializeAuth

export function useAuth() {
  return { ...auth.useAuth(), currentUser, authReady }
}
