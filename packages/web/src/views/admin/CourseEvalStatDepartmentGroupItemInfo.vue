<template>
  <GridPage
    title="本次课程质量评价学院分项统计汇总表"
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
      <p class="notice">行结构：每个指标分「人次 / 学院比例（%）/ 学校比例（%）」三行。</p>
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
  '/admin/course-eval-stat/department-group-item-info.jsonapi',
)

const gradeColumns = useMetaColumns(meta, 'grades')
const columns = computed<DataGridColumn[]>(() => [
  { colKey: 'item', title: '项目' },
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
