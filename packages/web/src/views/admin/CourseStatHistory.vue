<template>
  <GridPage
    title="教师个人的历史评级结果"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    :actions="gridActions"
    @page-change="goto"
    @action="onAction"
  >
    <template #actions>
      <t-button variant="outline" @click="router.back()">返回</t-button>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const route = useRoute()
const { rows, loading, error, page, reload, goto } = useListPath('/admin/course-stat/history.jsonapi', {
  'teacher.id': String(route.query['teacher.id'] ?? ''),
})

const columns: DataGridColumn[] = [
  { colKey: 'seq', title: '序号' },
  { colKey: 'semesterYearName', title: '学年学期' },
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'teachDepartName', title: '开课院系' },
  { colKey: 'categoryName', title: '课程分类' },
  { colKey: 'score', title: '总得分' },
  { colKey: 'gradeName', title: '档次' },
  { colKey: 'departRank', title: '院系排名' },
  { colKey: 'schoolRank', title: '全校排名' },
  { colKey: 'tickets', title: '参评人数' },
]

const gridActions = [{ code: 'info', label: '查看详情', selection: 'one' as const }]

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'info' && row) {
    router.push(`/admin/course-stat/info?id=${row.id}`)
  }
}

onMounted(() => void reload())
</script>
