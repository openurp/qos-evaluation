<template>
  <GridPage
    title="学校问卷评教总分统计"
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
  '/admin/depart-eval-stat/school-stat.jsonapi',
)

const columns: DataGridColumn[] = [
  { colKey: 'semester', title: '学年学期' },
  { colKey: 'questionnaireType', title: '问卷类型' },
  { colKey: 'totalScore', title: '全校得分' },
]

onMounted(() => void reload())
</script>
