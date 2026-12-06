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
          <label class="query-field">
            <span class="query-field-label">学生学号</span>
            <t-input v-model="studentCode" placeholder="请输入" clearable />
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
  '/admin/evaluate-statistics/stu-evaluate-results.jsonapi',
)

const { statQuery } = useStatFilters()
const questionColumns = useScoreColumns(meta, 'questions', 'q_')
const crn = ref('')
const studentCode = ref('')
const exporting = ref(false)

const baseColumns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'studentCode', title: '学生学号' },
  { colKey: 'studentName', title: '学生姓名' },
  { colKey: 'studentDepartment', title: '学生学院' },
  { colKey: 'adminClassName', title: '学生班级' },
  { colKey: 'teacherStaffCode', title: '教师工号' },
  { colKey: 'teacherName', title: '教师姓名' },
  { colKey: 'teacherTitle', title: '教师职称' },
  { colKey: 'teacherDepartment', title: '教师学院' },
]
const columns = computed<DataGridColumn[]>(() => [...baseColumns, ...questionColumns.value])

const gridActions = [{ code: 'export', label: '导出' }]

function onAction(action: { code: string }): void {
  if (action.code === 'export') void exportData()
}

function search(): void {
  void reload({
    query: {
      ...statQuery(),
      crn: crn.value || undefined,
      studentCode: studentCode.value || undefined,
    },
  })
}

async function exportData(): Promise<void> {
  exporting.value = true
  try {
    await exportForm('/admin/evaluate-statistics/stu-evaluate-results/export.jsonapi', {
      ...statQuery(),
      crn: crn.value || undefined,
      studentCode: studentCode.value || undefined,
    }, '学生评教明细.xlsx')
  } catch (e) {
    MessagePlugin.error(e instanceof Error ? e.message : String(e))
  } finally {
    exporting.value = false
  }
}

onMounted(() => search())
</script>
