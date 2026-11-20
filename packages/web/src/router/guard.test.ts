import { describe, expect, it } from 'vitest'
import { guardRoute } from '@/router/guard'

describe('guardRoute', () => {
  it('放行首页与教务首页（不查权限细节）', async () => {
    const deps = { ensurePermissions: async () => {}, canRoute: () => false }
    await expect(guardRoute('/', deps)).resolves.toBe(true)
    await expect(guardRoute('/admin', deps)).resolves.toBe(true)
  })

  it('已授权路由放行', async () => {
    const deps = { ensurePermissions: async () => {}, canRoute: (p: string) => p === '/teacher/course' }
    await expect(guardRoute('/teacher/course', deps)).resolves.toBe(true)
  })

  it('未授权时落到首个已授权候选页，而不是会再 redirect 的 /admin', async () => {
    const deps = {
      ensurePermissions: async () => {},
      canRoute: (p: string) => p === '/admin/course-stat',
    }
    await expect(guardRoute('/admin/course-eval-search', deps)).resolves.toEqual({
      path: '/admin/course-stat',
    })
  })

  it('无任何候选授权时回 /admin', async () => {
    const deps = { ensurePermissions: async () => {}, canRoute: () => false }
    await expect(guardRoute('/questionnaire/questionnaire/list', deps)).resolves.toEqual({
      path: '/admin',
    })
  })

  it('先等权限加载完成再判定', async () => {
    let loaded = false
    const deps = {
      ensurePermissions: async () => {
        loaded = true
      },
      canRoute: () => loaded,
    }
    await expect(guardRoute('/student/course', deps)).resolves.toBe(true)
    expect(loaded).toBe(true)
  })
})
