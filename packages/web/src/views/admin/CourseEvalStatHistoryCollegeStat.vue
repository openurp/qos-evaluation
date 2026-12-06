<template>
  <GridPage
    title="历史课程评教汇总"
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
      <div class="legacy-title" style="margin-top: 8px">课程质量评价全校汇总历史对比</div>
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
  '/admin/course-eval-stat/history-college-stat.jsonapi',
)

const gradeColumns = useMetaColumns(meta, 'grades')
const columns = computed<DataGridColumn[]>(() => [
  { colKey: 'semester', title: '学年学期' },
  { colKey: 'total', title: '总数' },
  ...gradeColumns.value,
])

onMounted(() => void reload({
  query: { 'semester.id': String(route.query['semester.id'] ?? '') || undefined },
}))
</script>
