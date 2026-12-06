<template>
  <GridPage
    title="评教统计"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
    @search="search"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">课程序号</span>
            <t-input v-model="crn" placeholder="请输入" clearable />
          </label>
          <div class="query-actions">
            <t-button variant="outline" type="submit">查询</t-button>
          </div>
        </template>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { useScoreColumns } from '@/composables/useScoreColumns'

const { rows, meta, loading, error, page, reload, goto } = useListPath(
  '/admin/evaluate-statistics/course-type-evaluate.jsonapi',
)

const route = useRoute()
const questionColumns = useScoreColumns(meta, 'questions', 'q_')
const crn = ref('')

const baseColumns: DataGridColumn[] = [
  { colKey: 'rank', title: '当前排名' },
  { colKey: 'teacherName', title: '姓名' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'times', title: '人次' },
]
const columns = computed<DataGridColumn[]>(() => [
  ...baseColumns,
  ...questionColumns.value,
  { colKey: 'totalScore', title: '总分' },
])

function search(): void {
  void reload({
    query: {
      crn: crn.value || undefined,
      'semester.id': textQuery('semester.id'),
      'department.id': textQuery('department.id'),
      'questionnaire.id': textQuery('questionnaire.id'),
      courseType: textQuery('courseType'),
    },
  })
}

function textQuery(key: string): string | undefined {
  const value = route.query[key]
  return typeof value === 'string' && value ? value : undefined
}

onMounted(() => search())
</script>
