<template>
  <GridPage
    title="课程分项得分统计"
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
  '/admin/course-eval-stat/department-group-score-info.jsonapi',
)

const baseColumns: DataGridColumn[] = [
  { colKey: 'seqNo', title: '课程序号' },
  { colKey: 'departmentName', title: '院系' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'teacherName', title: '教师名称' },
  { colKey: 'stdCount', title: '应选人数' },
  { colKey: 'validTickets', title: '实选人数' },
]
const indicatorColumns = useMetaColumns(meta, 'indicators')
const columns = computed<DataGridColumn[]>(() => [
  ...baseColumns,
  ...indicatorColumns.value,
  { colKey: 'total', title: '总评' },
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
