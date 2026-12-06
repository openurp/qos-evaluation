<template>
  <GridPage
    title="院系任务评教结果比较"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  >
    <template #actions>
      <t-button variant="outline" @click="router.back()">返回</t-button>
    </template>
    <template #default>
      <div class="legacy-title" style="margin-top: 8px">课程质量评价学院统计汇总表</div>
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
const { rows, meta, loading, error, page, reload, goto } = useListPath(
  '/admin/course-eval-stat/department-choice-config.jsonapi',
)

const gradeColumns = useMetaColumns(meta, 'grades')
const columns = computed<DataGridColumn[]>(() => [
  { colKey: 'departmentName', title: '院系名称' },
  { colKey: 'total', title: '总数' },
  ...gradeColumns.value,
])

onMounted(() => void reload({
  query: { 'semester.id': String(route.query['semester.id'] ?? '') || undefined },
}))
</script>
