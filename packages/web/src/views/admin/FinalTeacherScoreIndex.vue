<template>
  <GridPage
    title="教师综合评教结果"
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
            <span class="query-field-label">学年学期</span>
            <t-input v-model="semesterId" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师所属院系</span>
            <t-input v-model="departmentId" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师工号</span>
            <t-input v-model="staffCode" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师姓名</span>
            <t-input v-model="teacherName" placeholder="请输入" clearable />
          </label>
          <div class="query-actions">
            <t-button variant="outline" type="submit">查询</t-button>
          </div>
        </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import { MessagePlugin } from 'tdesign-vue-next'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { exportForm } from '@/utils/download'

const router = useRouter()
const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/final-teacher-score.jsonapi',
)

const semesterId = ref('')
const departmentId = ref('')
const staffCode = ref('')
const teacherName = ref('')
const exporting = ref(false)

const columns: DataGridColumn[] = [
  { colKey: 'teacherDepartment', title: '教师所属部门' },
  { colKey: 'teacherStaffCode', title: '教师工号' },
  { colKey: 'teacherName', title: '教师姓名' },
  { colKey: 'stdScore', title: '学生评教' },
  { colKey: 'supviScore', title: '督导评教' },
  { colKey: 'departScore', title: '院系评教' },
  { colKey: 'score', title: '最后得分' },
  { colKey: 'schoolRank', title: '全校排名' },
  { colKey: 'departRank', title: '院系排名' },
]

const gridActions = [
  { code: 'info', label: '查看', selection: 'one' as const },
  { code: 'export', label: '导出' },
]

function search(): void {
  void reload({
    query: {
      'semester.id': semesterId.value || undefined,
      'finalTeacherScore.teacher.department.id': departmentId.value || undefined,
      'finalTeacherScore.teacher.staff.code': staffCode.value || undefined,
      'finalTeacherScore.teacher.name': teacherName.value || undefined,
    },
  })
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'info' && row) {
    router.push(`/admin/final-teacher-score/info?id=${row.id}`)
  } else if (action.code === 'export') {
    void exportData()
  }
}

async function exportData(): Promise<void> {
  exporting.value = true
  try {
    await exportForm('/admin/final-teacher-score/export.jsonapi', {
      'semester.id': semesterId.value || undefined,
      'finalTeacherScore.teacher.department.id': departmentId.value || undefined,
      'finalTeacherScore.teacher.staff.code': staffCode.value || undefined,
      'finalTeacherScore.teacher.name': teacherName.value || undefined,
    }, 'finalTeacherScore.xlsx')
  } catch (e) {
    MessagePlugin.error(e instanceof Error ? e.message : String(e))
  } finally {
    exporting.value = false
  }
}

onMounted(() => void reload())
</script>
