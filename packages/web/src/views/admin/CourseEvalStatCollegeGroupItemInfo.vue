<template>
  <GridPage
    title="本次课程质量评价全校分项统计汇总表"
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
  '/admin/course-eval-stat/college-group-item-info.jsonapi',
)

const gradeColumns = useMetaColumns(meta, 'grades')
const columns = computed<DataGridColumn[]>(() => [
  { colKey: 'indicatorName', title: '问题类别' },
  { colKey: 'total', title: '总数' },
  ...gradeColumns.value,
])

onMounted(() => void reload({
  query: { 'semester.id': String(route.query['semester.id'] ?? '') || undefined },
}))
</script>
