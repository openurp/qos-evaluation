<template>
  <GridPage
    title="院系导师统计详细信息"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :selectable="false"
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
const { rows, loading, error, reload } = useListPath('/admin/evaluate-result-stat/info.jsonapi')

// FTL 主体为空页（仅工具栏），表格结构按统计明细通用列兜底
const columns: DataGridColumn[] = [
  { colKey: 'semesterName', title: '学期' },
  { colKey: 'clazzCrn', title: '选课号' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'teacherName', title: '教师姓名' },
  { colKey: 'departName', title: '院系名称' },
  { colKey: 'totalScore', title: '总分' },
]

onMounted(() => void reload({ query: { id: String(route.query.id ?? '') || undefined } }))
</script>
