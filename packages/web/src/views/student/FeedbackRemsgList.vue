<template>
  <GridPage
    title="评教回复及教师公告查询"
    :rows="visibleRows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  >
    <template #search>
      <t-radio-group v-model="tab" variant="default-filled" :options="tabOptions" @change="switchTab" />
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { h, onMounted, ref, computed } from 'vue'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useList } from '@/composables/useList'
import { apiClient } from '@/api/client'
import { studentApi } from '@/api/student'

type Row = Record<string, any>

const tab = ref<'my' | 'other' | 'ann'>('my')
const tabOptions = [
  { label: '我的评教回复', value: 'my' },
  { label: '其他的评教回复', value: 'other' },
  { label: '教师公告', value: 'ann' },
]

const { rows, loading, error, page, reload, goto } = useList((params) =>
  studentApi('/feedbacks/remsg-list.jsonapi').then((path) => apiClient.get(path, params)),
)

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

/** 后端带 kind 时按标签过滤；不带时各页签共用同一份数据。 */
const visibleRows = computed(() => {
  const all = rows.value as Row[]
  const typed = all.filter((row) => text(row.kind))
  if (typed.length === 0) return all
  const map: Record<string, string> = { my: 'my', other: 'other', ann: 'ann' }
  return typed.filter((row) => text(row.kind) === map[tab.value])
})

function repliesOf(row: Row): { time: string; content: string }[] {
  const list = row.remessages ?? row.replies ?? row.teacherRemessages ?? []
  if (!Array.isArray(list)) return []
  return list.map((item: any) => ({
    time: text(item?.createdAt ?? item?.evaluateAt),
    content: text(item?.remessage ?? item?.content ?? item?.contents),
  }))
}

type CellFn = NonNullable<DataGridColumn['cell']>
/** tdesign 运行时以 (h, params) 调用 column.cell，类型声明只有 params，这里做一次收窄。 */
const cell = (fn: (render: typeof h, params: { row: Row }) => unknown): CellFn => fn as unknown as CellFn

const columns: DataGridColumn[] = [
  {
    colKey: 'teacherName',
    title: '教师姓名',
    minWidth: 220,
    cell: cell((h, { row }) => {
      const r = row as Row
      const name = text(r.teacherName ?? r.teacher?.user?.name ?? r.teacher?.name ?? r.name)
      const replies = repliesOf(r)
      if (replies.length === 0) return name
      return h('div', {}, [
        h('div', {}, name),
        ...replies.map((reply) =>
          h(
            'div',
            { style: 'padding-left:16px;font-size:12px;color:var(--td-text-color-placeholder,#8a919f);' },
            `${reply.time} 回复：${reply.content}`,
          ),
        ),
      ])
    }),
  },
  {
    colKey: 'courseName',
    title: '课程名称',
    minWidth: 220,
    cell: cell((_h, { row }) => text((row as Row).courseName ?? (row as Row).course?.name)),
  },
  {
    colKey: 'teachDepart',
    title: '开课院系',
    minWidth: 180,
    cell: cell((_h, { row }) => text((row as Row).teachDepart?.name ?? (row as Row).teachDepartName ?? (row as Row).departName)),
  },
]

function switchTab(): void {
  page.pageNumber = 1
  void reload()
}

onMounted(() => void reload())
</script>
