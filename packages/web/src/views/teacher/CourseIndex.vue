<template>
  <GridPage
    title="期末课程评教"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  />
</template>

<script setup lang="ts">
import { h, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

type Row = Record<string, any>

const router = useRouter()
const { rows, loading, error, page, reload, goto } = useListPath('/teacher/course.jsonapi')

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

function pick(row: Row, ...paths: string[]): unknown {
  for (const path of paths) {
    let current: any = row
    for (const key of path.split('.')) {
      current = current === undefined || current === null ? undefined : current[key]
    }
    if (current !== undefined && current !== null && current !== '') return current
  }
  return undefined
}

type CellFn = NonNullable<DataGridColumn['cell']>
/** tdesign 运行时以 (h, params) 调用 column.cell，类型声明只有 params，这里做一次收窄。 */
const cell = (fn: (render: typeof h, params: { row: Row }) => unknown): CellFn => fn as unknown as CellFn

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号', width: 90 },
  { colKey: 'course.code', title: '课程代码', width: 100 },
  {
    colKey: 'course.name',
    title: '课程名称',
    minWidth: 200,
    cell: cell((h, { row }) => {
      const r = row as Row
      const name = text(pick(r, 'course.name'))
      return h(
        'a',
        {
          href: 'javascript:void(0)',
          onClick: (event: MouseEvent) => {
            event.preventDefault()
            void router.push({ path: '/teacher/course/info', query: { id: text(r.id) } })
          },
        },
        name,
      )
    }),
  },
  {
    colKey: 'teachDepart.name',
    title: '开课院系',
    width: 130,
    cell: cell((_h, { row }) => {
      const r = row as Row
      return text(pick(r, 'teachDepart.shortName', 'teachDepart.name'))
    }),
  },
  { colKey: 'category.name', title: '课程分类', minWidth: 130 },
  {
    colKey: 'feedback',
    title: '文字评教',
    width: 100,
    cell: cell((h, { row }) => {
      const r = row as Row
      const count = pick(r, 'feedbackCount', 'feedbacks', 'commentCount')
      const size = Array.isArray(count) ? count.length : Number(count ?? 0)
      if (!size) return ''
      return h(
        'a',
        {
          href: 'javascript:void(0)',
          onClick: (event: MouseEvent) => {
            event.preventDefault()
            void router.push({
              path: '/teacher/course/comments',
              query: { statId: text(r.id), crn: text(pick(r, 'crn')), courseName: text(pick(r, 'course.name')), teacherName: text(pick(r, 'teacher.name')) },
            })
          },
        },
        `查看 ${size}`,
      )
    }),
  },
  { colKey: 'grade.name', title: '档次', width: 70 },
  { colKey: 'departRank', title: '院系排名', width: 90 },
  { colKey: 'schoolRank', title: '全校排名', width: 90 },
  { colKey: 'tickets', title: '参评人数', width: 90 },
]

onMounted(() => void reload())
</script>
