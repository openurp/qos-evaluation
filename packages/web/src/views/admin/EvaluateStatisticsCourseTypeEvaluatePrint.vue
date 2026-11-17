<template>
  <GridPage
    title="评教统计"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  />
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/evaluate-statistics/course-type-evaluate-print.jsonapi',
)

const columns: DataGridColumn[] = [
  { colKey: 'schoolRank', title: '全校排名' },
  { colKey: 'rank', title: '当前排名' },
  { colKey: 'teacherName', title: '姓名' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'times', title: '人次' },
  { colKey: 'totalScore', title: '总分' },
]

onMounted(() => void reload())
</script>
