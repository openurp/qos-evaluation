import type { AppShellMenuItem } from '@beangle/ems-app/pc'

/**
 * 侧边菜单：按域分组（SPEC 六域前缀）。
 * 路由与菜单同源于 `page-map.tsv` 的 route 行，改台账时同步更新这里与 `router/index.ts`。
 */
export const shellMenus: AppShellMenuItem[] = [
  { path: '/admin', title: '教务管理' },
  { path: '/questionnaire', title: '问卷设置' },
  { path: '/department', title: '院系评教' },
  { path: '/student', title: '学生评教' },
  { path: '/teacher', title: '教师查询' },
  { path: '/public', title: '公开查询' },
]
