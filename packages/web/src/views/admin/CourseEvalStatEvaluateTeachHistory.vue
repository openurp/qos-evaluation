<template>
  <GridPage
    title="教师历史评教信息"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :selectable="false"
  >
    <template #summary>
      <t-descriptions :column="3" size="small" bordered>
        <t-descriptions-item label="教师姓名">{{ pick(detail, 'name') }}</t-descriptions-item>
        <t-descriptions-item label="职称">{{ pick(detail, 'title') }}</t-descriptions-item>
        <t-descriptions-item label="院系">{{ pick(detail, 'departmentName') }}</t-descriptions-item>
      </t-descriptions>
    </template>
    <template #actions>
      <t-button variant="outline" @click="router.back()">返回</t-button>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const route = useRoute()
const { rows, meta, loading, error, reload } = useListPath(
  '/admin/course-eval-stat/evaluate-teach-history.jsonapi',
)

const detail = computed<Record<string, unknown>>(() => (meta.value?.teacher ?? {}) as Record<string, unknown>)

function pick(source: unknown, ...keys: string[]): string {
  let current: unknown = source
  for (const key of keys) {
    if (current == null || typeof current !== 'object') return '-'
    current = (current as Record<string, unknown>)[key]
  }
  return current == null || current === '' ? '-' : String(current)
}

function formatCell(row: Record<string, unknown>, key: string): string {
  if (key === 'score') {
    const num = Number(row[key])
    if (Number.isFinite(num)) return num.toFixed(2)
  }
  return row[key] == null ? '' : String(row[key])
}

type CellFn = NonNullable<DataGridColumn['cell']>
const cell = (column: string): CellFn =>
  ((_h: unknown, { row }: { row: Record<string, unknown> }) => formatCell(row, column)) as unknown as CellFn

const columns: DataGridColumn[] = [
  { colKey: 'semester', title: '学年学期' },
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'courseTypeName', title: '课程类别' },
  { colKey: 'score', title: '得分', cell: cell('score') },
  { colKey: 'validTickets', title: '有效票数' },
  { colKey: 'departRank', title: '院系排名' },
  { colKey: 'schoolRank', title: '全校排名' },
]

onMounted(() => void reload({ query: { id: String(route.query.id ?? route.query['courseEvalStat.id'] ?? '') } }))
</script>
