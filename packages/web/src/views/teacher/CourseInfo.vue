<template>
  <GridPage
    title="课程评教统计详细信息"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  >
    <template #actions>
      <t-button variant="outline" @click="openReport">分析报告</t-button>
      <t-button variant="outline" @click="router.back()">返回</t-button>
    </template>
    <template #summary>
      <t-descriptions :column="3" size="small" bordered>
        <t-descriptions-item label="课程序号">{{ stat.crn }}</t-descriptions-item>
        <t-descriptions-item label="课程名称">{{ stat.courseName }}</t-descriptions-item>
        <t-descriptions-item label="开课院系">{{ stat.teachDepart }}</t-descriptions-item>
        <t-descriptions-item label="教师姓名">{{ stat.teacherName }}</t-descriptions-item>
        <t-descriptions-item label="参评人数">{{ stat.tickets }}</t-descriptions-item>
        <t-descriptions-item label="总分">{{ stat.score }}</t-descriptions-item>
      </t-descriptions>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { h, onMounted, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useList } from '@/composables/useList'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/teacher/course/info.jsonapi'
const route = useRoute()
const router = useRouter()

const stat = reactive({ crn: '', courseName: '', teachDepart: '', teacherName: '', tickets: '', score: '' })

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

const number = (value: unknown): string => {
  const num = Number(value)
  return Number.isFinite(num) ? num.toFixed(2) : text(value)
}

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

const { rows, loading, error, page, reload, goto } = useList(async (params) => {
  const doc = await apiClient.get(API, { ...params, query: { id: String(route.query.id ?? '') } })
  const data: any = doc.data
  let source: Row | null = null
  if (Array.isArray(data)) {
    if (data.length === 1 && (data[0]?.questionStats || data[0]?.stat)) source = data[0].stat ?? data[0]
  } else if (data) {
    source = data
  }
  if (source) {
    stat.crn = text(pick(source, 'crn'))
    stat.courseName = text(pick(source, 'course.name'))
    stat.teachDepart = text(pick(source, 'teachDepart.name'))
    stat.teacherName = text(pick(source, 'teacher.name'))
    stat.tickets = text(pick(source, 'tickets'))
    stat.score = number(pick(source, 'score'))
  }
  // 问题明细分页在 data[].questionStats，铺平成行再返回（useList 只认 JSON:API 资源）。
  const list: Row[] = Array.isArray(data)
    ? data.flatMap((item: Row) => item.questionStats ?? item.stats ?? [item])
    : ((data?.questionStats ?? data?.questions ?? []) as Row[])
  const flattened = list.map((item, index) => ({
    type: 'question-stat',
    id: String(item.id ?? index),
    attributes: { ...item, seq: index + 1 },
  }))
  return { ...doc, data: flattened as any }
})

type CellFn = NonNullable<DataGridColumn['cell']>
/** tdesign 运行时以 (h, params) 调用 column.cell，类型声明只有 params，这里做一次收窄。 */
const cell = (fn: (render: typeof h, params: { row: Row }) => unknown): CellFn => fn as unknown as CellFn

const columns: DataGridColumn[] = [
  { colKey: 'serial-number', title: '序号', width: 80 },
  {
    colKey: 'categoryName',
    title: '问题分类',
    minWidth: 180,
    cell: cell((_h, { row }) => text(pick(row as Row, 'question.indicator.name', 'indicator.name', 'categoryName'))),
  },
  {
    colKey: 'contents',
    title: '问题内容',
    minWidth: 320,
    cell: cell((_h, { row }) => text(pick(row as Row, 'question.contents', 'contents', 'questionContents'))),
  },
  {
    colKey: 'score',
    title: '平均得分',
    width: 110,
    cell: cell((_h, { row }) => number((row as Row).score ?? (row as Row).avgScore)),
  },
]

onMounted(() => void reload())

function openReport(): void {
  void router.push({
    path: '/teacher/course/report',
    query: { id: String(route.query.id ?? '') },
  })
}
</script>

<style scoped>
.stat-head {
  width: 100%;
}
.stat-head td {
  width: auto;
}
</style>
