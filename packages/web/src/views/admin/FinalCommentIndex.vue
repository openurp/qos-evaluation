<template>
  <GridPage
    title="期末文字评价"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">课程序号</span>
            <t-input v-model="crn" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程代码</span>
            <t-input v-model="courseCode" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程名称</span>
            <t-input v-model="courseName" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师工号</span>
            <t-input v-model="teacherStaffCode" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师姓名</span>
            <t-input v-model="teacherName" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">开课院系</span>
            <t-input v-model="teachDepartId" placeholder="请输入" clearable @enter="search" />
          </label>
          <div class="query-actions">
            <t-button variant="outline" @click="search">查询</t-button>
          </div>
        </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

const { rows, loading, error, page, reload, goto } = useListPath('/admin/final-comment.jsonapi')

const crn = ref('')
const courseCode = ref('')
const courseName = ref('')
const teacherStaffCode = ref('')
const teacherName = ref('')
const teachDepartId = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'teacherName', title: '教师姓名' },
  { colKey: 'contents', title: '内容' },
  { colKey: 'studentName', title: '学生' },
  { colKey: 'updatedAt', title: '反馈时间' },
]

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

onMounted(() => void reload())
</script>
