<template>
  <GridPage
    title="期末文字评价"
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
    <template #actions>
      <t-button variant="outline" @click="router.push('/admin/feedback')">过程文字评价</t-button>
    </template>
    <template #search>
          <label class="query-field">
            <span class="query-field-label">课程序号</span>
            <t-input v-model="crn" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程代码</span>
            <t-input v-model="courseCode" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程名称</span>
            <t-input v-model="courseName" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师工号</span>
            <t-input v-model="teacherStaffCode" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师姓名</span>
            <t-input v-model="teacherName" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">开课院系</span>
            <t-input v-model="teachDepartId" placeholder="请输入" clearable />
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
const { rows, loading, error, page, reload, goto } = useListPath('/admin/final-comment.jsonapi')

const crn = ref('')
const courseCode = ref('')
const courseName = ref('')
const teacherStaffCode = ref('')
const teacherName = ref('')
const teachDepartId = ref('')
const exporting = ref(false)

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'teacherName', title: '教师姓名' },
  { colKey: 'contents', title: '内容' },
  { colKey: 'studentName', title: '学生' },
  { colKey: 'updatedAt', title: '反馈时间' },
]

const gridActions = [{ code: 'export', label: '导出' }]

function onAction(action: { code: string }): void {
  if (action.code === 'export') void exportData()
}

function search(): void {
  void reload({
    query: {
      'finalComment.crn': crn.value || undefined,
      'finalComment.course.code': courseCode.value || undefined,
      'finalComment.course.name': courseName.value || undefined,
      'finalComment.teacher.staff.code': teacherStaffCode.value || undefined,
      'finalComment.teacher.name': teacherName.value || undefined,
      'finalComment.teachDepart.id': teachDepartId.value || undefined,
    },
  })
}

async function exportData(): Promise<void> {
  exporting.value = true
  try {
    await exportForm('/admin/final-comment/export.jsonapi', {
      'finalComment.crn': crn.value || undefined,
      'finalComment.course.code': courseCode.value || undefined,
      'finalComment.course.name': courseName.value || undefined,
      'finalComment.teacher.staff.code': teacherStaffCode.value || undefined,
      'finalComment.teacher.name': teacherName.value || undefined,
      'finalComment.teachDepart.id': teachDepartId.value || undefined,
    }, '课程文字评教.xlsx')
  } catch (e) {
    MessagePlugin.error(e instanceof Error ? e.message : String(e))
  } finally {
    exporting.value = false
  }
}

onMounted(() => void reload())
</script>
