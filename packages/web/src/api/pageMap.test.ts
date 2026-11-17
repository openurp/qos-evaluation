import { describe, expect, it } from 'vitest'
import { PageMapError, parseActionMap, parsePageMap, routeRows } from '@/api/pageMap'

const pageMapTsv = [
  'ftl\tkind\troute\tview\tapi\tused_by',
  'a/index.ftl\troute\t/admin/questionnaires\tsrc/views/admin/QuestionnairesIndex.vue\t/api/qos/evaluation/admin/questionnaires.jsonapi\t',
  'a/list.ftl\tfragment\t\t\t\t/admin/questionnaires',
  'b/index.ftl\troute\t/student/courses\tsrc/views/student/CoursesIndex.vue\t/api/qos/evaluation/student/1/courses.jsonapi\t',
].join('\n')

describe('parsePageMap', () => {
  it('解析 route 与 fragment 行', () => {
    const rows = parsePageMap(pageMapTsv)
    expect(rows).toHaveLength(3)
    expect(rows[0]).toMatchObject({ kind: 'route', route: '/admin/questionnaires' })
    expect(rows[1].usedBy).toEqual(['/admin/questionnaires'])
    expect(routeRows(rows)).toHaveLength(2)
  })

  it('拒绝非法 kind', () => {
    expect(() => parsePageMap('x.ftl\tother\t/admin/x\tsrc/v.vue\t/api/x\t')).toThrow(PageMapError)
  })

  it('拒绝越界 route 前缀', () => {
    expect(() => parsePageMap('x.ftl\troute\t/system/x\tsrc/v.vue\t/api/x\t')).toThrow(PageMapError)
  })

  it('拒绝缺 view 或 api 的 route 行', () => {
    expect(() => parsePageMap('x.ftl\troute\t/admin/x\t\t/api/x\t')).toThrow(PageMapError)
    expect(() => parsePageMap('x.ftl\troute\t/admin/x\tsrc/v.vue\t\t')).toThrow(PageMapError)
  })
})

describe('parseActionMap', () => {
  it('解析 33 行台账结构', () => {
    const tsv = [
      'action_file\tdomain\tws_class\tendpoints',
      'src/main/scala/x/web/action/admin/FooAction.scala\tadmin\tx.web.ws.admin.FooWS\tGET /admin/foos.jsonapi',
    ].join('\n')
    const rows = parseActionMap(tsv)
    expect(rows).toHaveLength(1)
    expect(rows[0].wsClass).toBe('x.web.ws.admin.FooWS')
    expect(rows[0].endpoints).toHaveLength(1)
  })

  it('拒绝缺 wsClass 的行', () => {
    expect(() => parseActionMap('a/FooAction.scala\tadmin\t\t')).toThrow(PageMapError)
  })
})
