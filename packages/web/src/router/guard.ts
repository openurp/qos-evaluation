/**
 * 路由守卫的可测核心（V2 单测对象）：
 * - 权限加载完成前不放行；
 * - 首页与教务首页始终可访问；
 * - 其余路由交给 canRoute（权限接口失败时 fail-open 由 permissions 层保证）。
 */
export interface GuardDeps {
  ensurePermissions: () => Promise<void>
  canRoute: (path: string) => boolean
}

export type GuardResult = true | { path: string }

export async function guardRoute(toPath: string, deps: GuardDeps): Promise<GuardResult> {
  await deps.ensurePermissions()
  if (toPath === '/' || toPath === '/admin' || deps.canRoute(toPath)) return true
  return { path: '/admin' }
}
