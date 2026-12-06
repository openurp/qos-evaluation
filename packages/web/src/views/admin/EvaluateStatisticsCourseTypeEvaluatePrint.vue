<template>
  <GridPage
    title="评教统计"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  >
    <template #actions>
      <t-button variant="outline" @click="printPage">打印</t-button>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { useScoreColumns } from '@/composables/useScoreColumns'
import { useStatFilters } from '@/composables/useStatFilters'

const { rows, meta, loading, error, page, reload, goto } = useListPath(
  '/admin/evaluate-statistics/course-type-evaluate-print.jsonapi',
)

const { statQuery } = useStatFilters()
const indicatorColumns = useScoreColumns(meta, 'indicators', 'i_')
const baseColumns: DataGridColumn[] = [
  { colKey: 'schoolRank', title: '全校排名' },
  { colKey: 'rank', title: '当前排名' },
  { colKey: 'teacherName', title: '姓名' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'times', title: '人次' },
]
const columns = computed<DataGridColumn[]>(() => [
  ...baseColumns,
  ...indicatorColumns.value,
  { colKey: 'totalScore', title: '总分' },
])

function printPage(): void {
  window.print()
}

onMounted(() => void reload({ query: statQuery() }))
</script>
