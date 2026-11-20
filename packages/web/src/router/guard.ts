/**
 * 路由守卫的可测核心（V2 单测对象）：
 * - 权限加载完成前不放行；
 * - 首页与教务首页始终可访问；
 * - 其余路由交给 canRoute；未授权时优先落到首个已授权的默认页，
 *   避免固定回 /admin 再被 redirect 到未授权子路由造成死循环。
 */
export interface GuardDeps {
  ensurePermissions: () => Promise<void>
  canRoute: (path: string) => boolean
}

export type GuardResult = true | { path: string }

/** 未授权时的候选落地页（按优先级）。 */
const FALLBACK_CANDIDATES = [
  '/admin/course-eval-search',
  '/admin/course-stat',
  '/admin/course-stat-search',
  '/admin/feedback',
  '/admin/final-comment',
  '/public/course-stat',
  '/teacher/course',
  '/teacher/feedback',
  '/student/course',
  '/questionnaire/questionnaire/list',
  '/department/depart-evaluate',
]

export async function guardRoute(toPath: string, deps: GuardDeps): Promise<GuardResult> {
  await deps.ensurePermissions()
  if (toPath === '/' || toPath === '/admin' || deps.canRoute(toPath)) return true
  const hit = FALLBACK_CANDIDATES.find((p) => p !== toPath && deps.canRoute(p))
  if (hit) return { path: hit }
  // 无任何候选授权时回 /admin（/admin 本身必须是真实页面，不能再 redirect）
  return { path: '/admin' }
}
