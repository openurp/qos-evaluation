<template>
  <GridPage
    :title="`本次课程质量评价学院汇总表${departmentName ? `（${departmentName}）` : ''}`"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :selectable="false"
  >
    <template v-if="summaryRows.length" #summary>
      <div class="summary-lines">
        <div v-for="row in summaryRows" :key="row.label" class="summary-line">
          <strong>{{ row.label }}</strong>
          <span v-for="(column, index) in scoreColumns" :key="column.colKey">
            {{ column.title }} {{ text(row.values[index + baseColumns.length]) }}
          </span>
          <span>总分 <b>{{ text(row.values[row.values.length - 1]) }}</b></span>
        </div>
      </div>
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
import { useScoreCountColumns } from '@/composables/useScoreColumns'

const router = useRouter()
const route = useRoute()
const { rows, meta, loading, error, reload } = useListPath(
  '/admin/course-eval-stat/department-history-detail.jsonapi',
)

const baseColumns: DataGridColumn[] = [
  { colKey: 'departRank', title: '学院排名' },
  { colKey: 'schoolRank', title: '全校排名' },
  { colKey: 'teacherName', title: '教师名称' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'validTickets', title: '评教人数' },
]
const scoreColumns = useScoreCountColumns(meta)
const columns = computed<DataGridColumn[]>(() => [
  ...baseColumns,
  ...scoreColumns.value,
  { colKey: 'total', title: '总分' },
])

const departmentName = computed(() => text(meta.value?.departmentName))

function summaryValues(label: string, scores: number[]): unknown[] {
  const total = scores.reduce((sum, value) => sum + Number(value || 0), 0)
  return [label, '', '', '', '', ...scores, total.toFixed(2)]
}

const summaryRows = computed(() => {
  const summary = meta.value?.summary as { department?: number[]; school?: number[] } | undefined
  if (!summary) return []
  const rows: { label: string; values: unknown[] }[] = []
  if (summary.department?.length) {
    rows.push({
      label: '学院平均分',
      values: summaryValues('学院平均分', summary.department),
    })
  }
  if (summary.school?.length) {
    rows.push({
      label: '学校平均分',
      values: summaryValues('学校平均分', summary.school),
    })
  }
  return rows
})

function text(value: unknown): string {
  return value == null ? '' : String(value)
}

onMounted(() => {
  const sem = String(route.query['semester.id'] ?? route.query.id ?? '').replace(/^sem-/, '')
  void reload({
    query: {
      'semester.id': sem || undefined,
      'department.id': String(route.query['department.id'] ?? '') || undefined,
    },
  })
})
</script>
