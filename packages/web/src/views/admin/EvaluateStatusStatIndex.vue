<template>
  <GridPage
    title="评教情况统计"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">学年学期</span>
            <t-input v-model="semesterId" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">开课院系</span>
            <t-input v-model="departmentId" placeholder="请输入" clearable @enter="search" />
          </label>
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
            <span class="query-field-label">教师姓名</span>
            <t-input v-model="teacherName" placeholder="请输入" clearable @enter="search" />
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

const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/evaluate-status-stat.jsonapi',
)

const semesterId = ref('')
const departmentId = ref('')
const crn = ref('')
const courseCode = ref('')
const courseName = ref('')
const teacherName = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'departmentName', title: '部门' },
  { colKey: 'haveFinish', title: '实评人次' },
  { colKey: 'countAll', title: '总评人次' },
  { colKey: 'finishRate', title: '人次完成率' },
  { colKey: 'stdFinish', title: '实评人数' },
  { colKey: 'stdAll', title: '总评人数' },
  { colKey: 'stdRate', title: '人数完成率' },
]

function search(): void {
  void reload({
    query: {
      'semester.id': semesterId.value || undefined,
      'department.id': departmentId.value || undefined,
      'clazz.crn': crn.value || undefined,
      'course.code': courseCode.value || undefined,
      'course.name': courseName.value || undefined,
      'teacher.name': teacherName.value || undefined,
    },
  })
}

onMounted(() => void reload())
</script>
