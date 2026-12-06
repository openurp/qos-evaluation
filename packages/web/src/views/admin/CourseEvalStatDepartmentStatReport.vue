<template>
  <GridPage
    title="院系课程评教详情"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :selectable="false"
  >
    <template #actions>
      <t-button variant="outline" @click="router.back()">返回</t-button>
    </template>
    <template #default>
      <p class="notice">每个学院两行：第一行「学院（平均分）」，第二行「人数」与各选项占比。</p>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { useMetaColumns } from '@/composables/useScoreColumns'

const router = useRouter()
const route = useRoute()
const { rows, meta, loading, error, reload } = useListPath(
  '/admin/course-eval-stat/department-stat-report.jsonapi',
)

const optionColumns = useMetaColumns(meta, 'options')
const columns = computed<DataGridColumn[]>(() => [
  { colKey: 'departmentName', title: '学院（平均分）' },
  { colKey: 'stdCount', title: '人数' },
  ...optionColumns.value,
])

onMounted(() => void reload({ query: { 'semester.id': String(route.query['semester.id'] ?? '') || undefined } }))
</script>
