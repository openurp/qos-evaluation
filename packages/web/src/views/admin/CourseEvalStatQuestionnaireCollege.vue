<template>
  <GridPage
    title="本次课程质量评价分类汇总表"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :selectable="false"
  >
    <template v-if="summaryRow" #summary>
      <div class="summary-lines">
        <div class="summary-line">
          <strong>全校平均分</strong>
          <span v-for="(column, index) in scoreColumns" :key="column.colKey">
            {{ column.title }} {{ text(summaryRow[index + baseColumns.length]) }}
          </span>
          <span>总分 <b>{{ text(summaryRow[summaryRow.length - 1]) }}</b></span>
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
  '/admin/course-eval-stat/questionnaire-college.jsonapi',
)

const baseColumns: DataGridColumn[] = [
  { colKey: 'schoolRank', title: '排名' },
  { colKey: 'teacherName', title: '教师姓名' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'validTickets', title: '评教人数' },
  { colKey: 'departmentName', title: '所在学院' },
]
const scoreColumns = useScoreCountColumns(meta)
const columns = computed<DataGridColumn[]>(() => [
  ...baseColumns,
  ...scoreColumns.value,
  { colKey: 'total', title: '总分' },
])

const summaryRow = computed(() => {
  const summary = meta.value?.summary as { school?: number[] } | undefined
  const scores = summary?.school
  if (!scores?.length) return null
  const total = scores.reduce((sum, value) => sum + Number(value || 0), 0)
  return ['平均分', '', '', '', '', ...scores, total.toFixed(2)]
})

function text(value: unknown): string {
  return value == null ? '' : String(value)
}

onMounted(() => void reload({ query: { 'semester.id': String(route.query['semester.id'] ?? '') || undefined } }))
</script>
