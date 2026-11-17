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
    <template #search>
          <label class="query-field">
            <span class="query-field-label">课程序号</span>
            <t-input v-model="crn" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">学生学号</span>
            <t-input v-model="studentCode" placeholder="请输入" clearable @enter="search" />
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
  '/admin/evaluate-statistics/stu-evaluate-results.jsonapi',
)

const crn = ref('')
const studentCode = ref('')

const columns: DataGridColumn[] = [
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

function search(): void {
  void reload({
    query: { crn: crn.value || undefined, studentCode: studentCode.value || undefined },
  })
}

onMounted(() => void reload())
</script>
