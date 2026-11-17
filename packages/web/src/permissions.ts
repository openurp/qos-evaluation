import { createEmsPermissions } from '@beangle/ems-app'
import { getApiUrl, isCrossOriginUrl } from '@/config'
import { sessionService } from '@/auth'

let permissionPayloadEmpty = false

const permissionFetcher: typeof fetch = async (input, init) => {
  permissionPayloadEmpty = false
  const response = await fetch(input, init)
  if (!response.ok) return response
  try {
    const payload = await response.clone().json()
    permissionPayloadEmpty = Array.isArray(payload) && payload.length === 0
  } catch {
    // 非 JSON 响应交给权限组件按加载失败处理。
  }
  return response
}

/**
 * 前台权限集成（应用侧配置）。
 *
 * 权限数据由 EMS 平台提供：`openurp-starter-web` 的 `PermissionWS` 已把当前登录用户
 * 在本应用（`qos-evaluation`）里的功能资源转发到 `GET /api/qos/evaluation/permissions.json`，
 * 返回扁平资源名数组，应用后端不需要自己实现该接口。
 *
 * - 通用匹配与容错逻辑在 `@beangle/ems-app` 的 `createEmsPermissions` 中：
 *   接口未部署或请求失败时 fail-open（不隐藏功能），后端始终是最终访问控制方；
 *   成功加载后按授权结果过滤菜单与路由。
 */
const permissions = createEmsPermissions({
  permissionsPath: '/api/qos/evaluation/permissions.json',
  resourcePrefix: '/api/qos/evaluation',
  getApiUrl,
  isCrossOriginUrl,
  fetcher: permissionFetcher,
  getToken: () => sessionService.getToken(),
  getAuthHeaders: () => sessionService.getAuthHeaders(),
  requireLogin: (redirectUrl) => sessionService.requireLogin(redirectUrl),
})

/** 当前用户是否拥有该路由（菜单、入口、路由守卫都基于它）。 */
export const canRoute = (path: string): boolean => {
  if (permissionPayloadEmpty || permissions.canRoute(path)) return true
  const routeKey = path.split(/[?#]/)[0].replace(/\/+$/, '') || '/'
  return permissions.can(path, routeKey)
}
/** 当前用户在该路由下是否可访问指定 API 资源（按钮、链接基于它）。 */
export const can = (route: string, resource: string): boolean =>
  permissionPayloadEmpty || permissions.can(route, resource)
/** 拉取权限数据；失败时 fail-open 并告警。 */
export const initializePermissions = permissions.initialize
/** 供路由守卫使用：确保权限已加载完成。 */
export const ensurePermissions = permissions.ensureLoaded
