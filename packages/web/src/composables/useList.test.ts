import { describe, expect, it } from 'vitest'
import { useList } from '@/composables/useList'

describe('useList（JSON:API 适配）', () => {
  it('把 data 资源解包成行并同步分页 meta', async () => {
    const loader = async () => ({
      data: [
        { type: 'questionnaire', id: '7', attributes: { description: '2026秋问卷' } },
        { type: 'questionnaire', id: '8', attributes: { description: '另一个' } },
      ],
      meta: { page: { number: 3, size: 20, total: 55 } },
    })
    const list = useList(loader as never)
    await list.reload()
    expect(list.rows.value).toHaveLength(2)
    expect(list.rows.value[0]).toMatchObject({ id: '7', description: '2026秋问卷' })
    expect(list.page).toMatchObject({ pageNumber: 3, pageSize: 20, total: 55 })
  })

  it('加载失败时置错误并清空行（页面不崩）', async () => {
    const list = useList(async () => {
      throw new Error('boom')
    })
    await list.reload()
    expect(list.error.value).toBe('boom')
    expect(list.rows.value).toEqual([])
    expect(list.loading.value).toBe(false)
  })

  it('缺 meta 时以行数作为 total', async () => {
    const list = useList(async () => ({ data: [{ type: 'x', id: '1', attributes: {} }] }) as never)
    await list.reload()
    expect(list.page.total).toBe(1)
  })

  it('保留非 JSON:API 的扁平资源（明细接口）', async () => {
    const list = useList(async () => ({
      data: [
        { id: '1', type: 'course-eval-stats', seqNo: '1401', teacherName: '孔晓波' },
        { id: '2', type: 'course-question-stats', contents: '维度1' },
      ],
    }) as never)
    await list.reload()
    expect(list.rows.value[0]).toMatchObject({ id: '1', type: 'course-eval-stats', seqNo: '1401' })
    expect(list.rows.value[1]).toMatchObject({ type: 'course-question-stats', contents: '维度1' })
  })
})
