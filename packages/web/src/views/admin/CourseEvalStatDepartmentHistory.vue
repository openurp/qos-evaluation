<template>
  <GridPage
    title="课程质量评价学院汇总历史对比"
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
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { useMetaColumns } from '@/composables/useScoreColumns'

const router = useRouter()
const route = useRoute()
const { rows, meta, loading, error, reload } = useListPath(
  '/admin/course-eval-stat/department-history.jsonapi',
)

const gradeColumns = useMetaColumns(meta, 'grades')
const columns = computed<DataGridColumn[]>(() => [
  { colKey: 'time', title: '评价时间' },
  { colKey: 'avgDepart', title: '平均分-学院' },
  { colKey: 'avgCollege', title: '平均分-学校' },
  ...gradeColumns.value.flatMap((g) => [
    { colKey: `${String(g.colKey)}CountDepart`, title: `${String(g.title)}（人次）-学院` },
    { colKey: `${String(g.colKey)}CountCollege`, title: `${String(g.title)}（人次）-学校` },
    { colKey: `${String(g.colKey)}RatioDepart`, title: `所占比例（%）-学院-${String(g.title)}` },
    { colKey: `${String(g.colKey)}RatioCollege`, title: `所占比例（%）-学校-${String(g.title)}` },
  ]),
])

onMounted(() => void reload({
  query: {
    'semester.id': String(route.query['semester.id'] ?? '') || undefined,
    'department.id': String(route.query['department.id'] ?? '') || undefined,
  },
}))
</script>
