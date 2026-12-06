<template>
  <GridPage
    title="评教统计"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    :actions="gridActions"
    @page-change="goto"
    @action="onAction"
    @search="search"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">课程序号</span>
            <t-input v-model="crn" placeholder="请输入" clearable />
          </label>
          <div class="query-actions">
            <t-button variant="outline" type="submit">查询</t-button>
          </div>
        </template>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { DataGridColumn } from '@beangle/bui-vue'
import { MessagePlugin } from 'tdesign-vue-next'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { useScoreColumns } from '@/composables/useScoreColumns'
import { useStatFilters } from '@/composables/useStatFilters'
import { exportForm } from '@/utils/download'

const { rows, meta, loading, error, page, reload, goto } = useListPath(
  '/admin/evaluate-statistics/lesson-tea-evaluate.jsonapi',
)

const { statQuery } = useStatFilters()
const indicatorColumns = useScoreColumns(meta, 'indicators', 'i_')
const crn = ref('')
const exporting = ref(false)

const baseColumns = computed<DataGridColumn[]>(() => [
  { colKey: 'rank', title: '当前排名' },
  { colKey: 'teachDepartName', title: '开课院系' },
  { colKey: 'teacherName', title: '姓名' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'validTickets', title: '有效票数' },
])
const columns = computed<DataGridColumn[]>(() => [
  ...baseColumns.value,
  ...indicatorColumns.value,
  { colKey: 'totalScore', title: '总评' },
])

const gridActions = [
  { code: 'print', label: '打印' },
  { code: 'export', label: '导出' },
]

function onAction(action: { code: string }): void {
  if (action.code === 'print') printPage()
  else if (action.code === 'export') void exportData()
}

function search(): void {
  void reload({ query: { ...statQuery(), crn: crn.value || undefined } })
}

function printPage(): void {
  window.print()
}

async function exportData(): Promise<void> {
  exporting.value = true
  try {
    await exportForm('/admin/evaluate-statistics/lesson-tea-evaluate/export.jsonapi', {
      ...statQuery(),
      crn: crn.value || undefined,
    }, '课程教师评教统计.xlsx')
  } catch (e) {
    MessagePlugin.error(e instanceof Error ? e.message : String(e))
  } finally {
    exporting.value = false
  }
}

onMounted(() => search())
</script>
