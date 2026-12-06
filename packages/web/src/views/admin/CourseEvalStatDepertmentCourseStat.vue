<template>
  <GridPage
    title="本次课程质量评价学院统计汇总表"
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
      <p class="notice">每个学院两行：第一行「学院（平均分）」，第二行「人数」与「学院比例（%）」。</p>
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
  '/admin/course-eval-stat/depertment-course-stat.jsonapi',
)

const gradeColumns = useMetaColumns(meta, 'grades')
const columns = computed<DataGridColumn[]>(() => [
  { colKey: 'departmentName', title: '学院（平均分）' },
  { colKey: 'rowType', title: '类型' },
  ...gradeColumns.value,
])

onMounted(() => {
  void reload({
    query: {
      'semester.id': String(route.query['semester.id'] ?? '') || undefined,
      'department.id': String(route.query['department.id'] ?? '') || undefined,
    },
  })
})
</script>
