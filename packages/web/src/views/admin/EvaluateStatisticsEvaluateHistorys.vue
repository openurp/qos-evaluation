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
    @search="search"
    @action="onAction"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">课程序号</span>
            <t-input v-model="crn" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程名称</span>
            <t-input
        v-model="courseName"
        placeholder="请输入"
        clearable
      />
          </label>
          <div class="query-actions">
            <t-button variant="outline" type="submit">查询</t-button>
          </div>
        </template>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { useScoreColumns } from '@/composables/useScoreColumns'
import { useStatFilters } from '@/composables/useStatFilters'

const router = useRouter()
const { rows, meta, loading, error, page, reload, goto } = useListPath(
  '/admin/evaluate-statistics/evaluate-historys.jsonapi',
)

const { statQuery } = useStatFilters()
const questionColumns = useScoreColumns(meta, 'questions', 'q_')
const crn = ref('')
const courseName = ref('')

const baseColumns: DataGridColumn[] = [
  { colKey: 'schoolRank', title: '全校排名' },
  { colKey: 'rank', title: '当前排名' },
  { colKey: 'teacherStaffCode', title: '工号' },
  { colKey: 'teacherName', title: '姓名' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'teacherDepartment', title: '教师所在院系' },
  { colKey: 'times', title: '人次' },
]
const columns = computed<DataGridColumn[]>(() => [
  ...baseColumns,
  ...questionColumns.value,
  { colKey: 'totalScore', title: '总分' },
])

const gridActions = [{ code: 'info', label: '查看', selection: 'one' as const }]

function search(): void {
  void reload({
    query: {
      ...statQuery(),
      crn: crn.value || undefined,
      courseName: courseName.value || undefined,
    },
  })
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'info' && row) {
    router.push(`/admin/evaluate-statistics/tea-evaluate-info?id=${row.id}`)
  }
}

onMounted(() => search())
</script>
