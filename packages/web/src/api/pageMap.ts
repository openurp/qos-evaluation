/**
 * `page-map.tsv` / `action-map.tsv` 解析器（V2 单测对象）。
 *
 * 台账是"全量迁移"的机器判据（SPEC Q11）：147 行 FTL、33 行旧 Action，
 * 这里只负责把 TSV 解析成结构化数据与做字段合法性检查，不关心视图内容。
 */

export type PageKind = 'route' | 'fragment'

export interface PageMapRow {
  ftl: string
  kind: PageKind
  route: string
  view: string
  api: string
  usedBy: string[]
}

export interface ActionMapRow {
  actionFile: string
  domain: string
  wsClass: string
  endpoints: string[]
}

/** 六域路由前缀（SPEC §5 页面台账）。 */
export const ROUTE_PREFIXES = ['/admin', '/student', '/teacher', '/department', '/questionnaire', '/public'] as const

export class PageMapError extends Error {}

function splitLines(text: string): string[] {
  return text.split(/\r?\n/).filter((line) => line.trim().length > 0 && !line.startsWith('#'))
}

function cells(line: string): string[] {
  return line.split('\t').map((cell) => cell.trim())
}

/** 解析 page-map.tsv；抛 PageMapError 表示结构非法。 */
export function parsePageMap(text: string): PageMapRow[] {
  const rows: PageMapRow[] = []
  for (const [index, line] of splitLines(text).entries()) {
    const c = cells(line)
    if (c[0] === 'ftl') continue
    const [ftl, kind, route, view, api, usedBy] = [c[0] ?? '', c[1] ?? '', c[2] ?? '', c[3] ?? '', c[4] ?? '', c[5] ?? '']
    if (!ftl) throw new PageMapError(`第 ${index + 1} 行缺少 ftl`)
    if (kind !== 'route' && kind !== 'fragment') {
      throw new PageMapError(`${ftl}: kind 必须是 route|fragment，实际 ${kind || '(空)'}`)
    }
    if (kind === 'route') {
      if (!ROUTE_PREFIXES.some((p) => route.startsWith(p))) {
        throw new PageMapError(`${ftl}: route 必须以 ${ROUTE_PREFIXES.join('/')} 之一开头，实际 ${route || '(空)'}`)
      }
      if (!view || !api) throw new PageMapError(`${ftl}: route 行必须同时给出 view 与 api`)
    }
    rows.push({
      ftl,
      kind,
      route,
      view,
      api,
      usedBy: usedBy.split(',').map((s) => s.trim()).filter(Boolean),
    })
  }
  return rows
}

/** 解析 action-map.tsv；抛 PageMapError 表示结构非法。 */
export function parseActionMap(text: string): ActionMapRow[] {
  const rows: ActionMapRow[] = []
  for (const [index, line] of splitLines(text).entries()) {
    const c = cells(line)
    if (c[0] === 'action_file') continue
    const [actionFile, domain, wsClass, endpoints] = [c[0] ?? '', c[1] ?? '', c[2] ?? '', c[3] ?? '']
    if (!actionFile) throw new PageMapError(`第 ${index + 1} 行缺少 action_file`)
    if (!domain || !wsClass) throw new PageMapError(`${actionFile}: domain 与 wsClass 必填`)
    rows.push({
      actionFile,
      domain,
      wsClass,
      endpoints: endpoints.split(',').map((s) => s.trim()).filter(Boolean),
    })
  }
  return rows
}

/** route 行清单（e2e 全量渲染的输入）。 */
export function routeRows(rows: PageMapRow[]): PageMapRow[] {
  return rows.filter((row) => row.kind === 'route')
}
