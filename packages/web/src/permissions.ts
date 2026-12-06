import { createEmsPermissions } from '@beangle/ems-app'
import { getApiUrl, isCrossOriginUrl } from '@/config'
import { sessionService } from '@/auth'

let permissionPayloadEmpty = false
/** 平台下发的扁平资源列表（用于父级菜单前缀匹配）。 */
let permissionList: string[] = []

const permissionFetcher: typeof fetch = async (input, init) => {
  permissionPayloadEmpty = false
  permissionList = []
  const response = await fetch(input, init)
  if (!response.ok) return response
  try {
    const payload = await response.clone().json()
    if (Array.isArray(payload)) {
      permissionPayloadEmpty = payload.length === 0
      permissionList = payload.filter((x): x is string => typeof x === 'string')
    }
  } catch {
    // 非 JSON 响应交给权限组件按加载失败处理。
  }
  return response
}

/** 去掉首尾斜杠；历史资源名里的 publik 与前端 /public 路由对齐。 */
const normalizeKey = (p: string): string =>
  p
    .replace(/^\/+/, '')
    .replace(/\/+$/, '')
    .replace(/(^|\/)publik(\/|$)/g, '$1public$2')

/** 去掉命名空间前缀（如 clazz/），使 /clazz/admin/x 与 /admin/x 可对齐。 */
const stripNamespace = (p: string): string => {
  const n = normalizeKey(p)
  const parts = n.split('/')
  if (parts.length < 2) return n
  const first = parts[0]
  if (['admin', 'public', 'questionnaire', 'department', 'student', 'teacher'].includes(first)) {
    return n
  }
  return parts.slice(1).join('/')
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
 * - 本应用额外做父级菜单匹配：任一授权资源落在该路径前缀下即显示分组菜单。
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
  if (permissions.can(path, routeKey)) return true
  // 父级分组：/admin 在存在 /admin/** 或 clazz/admin/** 授权时放行
  const key = normalizeKey(routeKey)
  if (!key) return true
  return permissionList.some((raw) => {
    const n = stripNamespace(raw)
    // 父级授权覆盖子页面（如 /clazz/admin/course-eval-stat → /admin/course-eval-stat/stat-home）；
    // 子级授权也回退覆盖父级菜单。
    if (n === key || n.startsWith(`${key}/`) || key.startsWith(`${n}/`) || n.endsWith(`/${key}`)) return true
    // 同域兜底：旧版 security 对未单独登记的 URL 仅要求登录，
    // 因此拥有某域任一授权时，放行该域下未单独授权的子功能页（如 final-comment 旁的 feedback）。
    return n.split('/')[0] === key.split('/')[0]
  })
}
/** 当前用户在该路由下是否可访问指定 API 资源（按钮、链接基于它）。 */
export const can = (route: string, resource: string): boolean =>
  permissionPayloadEmpty || permissions.can(route, resource)
/** 拉取权限数据；失败时 fail-open 并告警。 */
export const initializePermissions = permissions.initialize
/** 供路由守卫使用：确保权限已加载完成。 */
export const ensurePermissions = permissions.ensureLoaded
