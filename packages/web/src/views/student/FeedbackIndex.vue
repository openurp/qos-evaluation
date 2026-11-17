<template>
  <GridPage
    title="文字评教"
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
import { useList } from '@/composables/useList'
import { apiClient } from '@/api/client'
import { studentApi } from '@/api/student'

type Row = Record<string, any>

const router = useRouter()

/** 学生域列表：路径含 {studentId} 占位，装载前先解析学生 id。 */
const { rows, loading, error, page, reload, goto } = useList(async (params) => {
  const path = await studentApi('/feedbacks.jsonapi')
  return apiClient.get(path, params)
})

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

function teacherNames(row: Row): string {
  const teachers = pick(row, 'teachers', 'clazz.teachers')
  if (Array.isArray(teachers)) {
    return teachers
      .map((t: any) => text(t?.user?.name ?? t?.name))
      .filter(Boolean)
      .join('、')
  }
  return text(pick(row, 'teacher.name', 'teacher.user.name'))
}

function evaluated(row: Row): boolean {
  const flag = pick(row, 'evaluated', 'evaluate', 'flag')
  if (typeof flag === 'boolean') return flag
  const state = text(pick(row, 'evaluateState', 'state'))
  return state === '1' || state === 'true' || state === 'evaluated' || state === '已评教'
}

function gotoEvaluate(row: Row): void {
  const clazzId = text(pick(row, 'clazz.id', 'id'))
  const teachers = pick(row, 'teachers', 'clazz.teachers')
  const firstTeacher = Array.isArray(teachers) && teachers.length > 0 ? teachers[0] : undefined
  const teacherId = text(firstTeacher?.id ?? pick(row, 'teacher.id'))
  void router.push({
    path: '/student/feedback/load-text-evaluate',
    query: {
      evaluateId: teacherId ? `${clazzId},${teacherId}` : clazzId,
      state: evaluated(row) ? 'update' : 'evaluate',
      courseName: text(pick(row, 'course.name', 'clazz.course.name')),
      teacherName: teacherNames(row),
    },
  })
}

type CellFn = NonNullable<DataGridColumn['cell']>
/** tdesign 运行时以 (h, params) 调用 column.cell，类型声明只有 params，这里做一次收窄。 */
const cell = (fn: (render: typeof h, params: { row: Row }) => unknown): CellFn => fn as unknown as CellFn

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号', width: 100 },
  { colKey: 'course.code', title: '课程代码', width: 110 },
  { colKey: 'course.name', title: '课程名称', minWidth: 200 },
  { colKey: 'teachDepart.name', title: '开课院系', minWidth: 140 },
  {
    colKey: 'teacherName',
    title: '教师姓名',
    minWidth: 110,
    cell: cell((_h, { row }) => teacherNames(row as Row)),
  },
  {
    colKey: 'evaluated',
    title: '是否评教',
    width: 90,
    cell: cell((_h, { row }) => (evaluated(row as Row) ? '已评教' : '未评教')),
  },
  {
    colKey: 'operation',
    title: '操作',
    width: 110,
    cell: cell((h, { row }) => {
      const r = row as Row
      const label = evaluated(r) ? '修改结果' : '进行评估'
      return h(
        'a',
        {
          href: 'javascript:void(0)',
          onClick: (event: MouseEvent) => {
            event.preventDefault()
            gotoEvaluate(r)
          },
        },
        label,
      )
    }),
  },
]

onMounted(() => void reload())
</script>
