<template>
  <GridPage
    title="问题列表"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    :actions="gridActions"
    @page-change="goto"
    @action="onAction"
  >
    <template #actions>
      <t-button variant="outline" @click="goBack">返回问卷</t-button>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { h, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

type Row = Record<string, any>

const API = '/questionnaire/questionnaires/search-question.jsonapi'
/** 与 QuestionnaireForm 约定的跨页传递键。 */
const PICKED_KEY = 'qos.questionnaire.pickedQuestions'

const router = useRouter()
const { rows, loading, error, page, reload, goto } = useListPath(API)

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

/** 与 FTL 的 b.boxcol 对应：单选一行后点“添加”。 */
const selectionColumn: DataGridColumn = {
  colKey: 'row-select',
  type: 'single',
  width: 40,
  minWidth: 40,
  fixed: 'left',
  align: 'center',
}

const columns: DataGridColumn[] = [
  selectionColumn,
  {
    colKey: 'indicator',
    title: '问题类型',
    minWidth: 140,
    cell: cell((_h, { row }) => text(pick(row as Row, 'indicator.name', 'questionType.name', 'typeName'))),
  },
  {
    colKey: 'contents',
    title: '问题内容',
    minWidth: 340,
    cell: cell((_h, { row }) => text((row as Row).contents ?? (row as Row).content)),
  },
  {
    colKey: 'depart',
    title: '创建部门',
    minWidth: 160,
    cell: cell((_h, { row }) => text(pick(row as Row, 'depart.name', 'department.name', 'departName'))),
  },
  {
    colKey: 'score',
    title: '问题分值',
    width: 110,
    cell: cell((_h, { row }) => {
      const score = Number((row as Row).score ?? 0)
      return Number.isFinite(score) ? score.toFixed(1) : ''
    }),
  },
]

/** 与 FTL toolbar 一致：添加选中的问题。 */
const gridActions = [{ code: 'add', label: '添加', selection: 'one' as const }]

function onAction(action: { code: string }, row?: Row): void {
  if (action.code !== 'add' || !row) return
  const picked = {
    typeName: text(pick(row, 'indicator.name', 'questionType.name', 'typeName')),
    contents: text(row.contents ?? row.content),
    score: Number(row.score) || 0,
    priority: Number(row.priority) || 1,
    options: [],
  }
  try {
    const raw = sessionStorage.getItem(PICKED_KEY)
    const list = raw ? JSON.parse(raw) : []
    list.push(picked)
    sessionStorage.setItem(PICKED_KEY, JSON.stringify(list))
  } catch {
    sessionStorage.setItem(PICKED_KEY, JSON.stringify([picked]))
  }
  void router.push('/questionnaire/questionnaire/form')
}

function goBack(): void {
  void router.push('/questionnaire/questionnaire/form')
}

onMounted(() => void reload())
</script>
