<template>
  <GridPage
    title="评教统计"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">学年学期</span>
            <t-input v-model="semesterId" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">院系</span>
            <t-input v-model="departmentId" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">查看类型</span>
            <t-select
        v-model="searchType"
        :options="searchTypeOptions"
        placeholder="全部"
        clearable
      />
          </label>
          <div class="query-actions">
            <t-button variant="outline" @click="search">查询</t-button>
          </div>
        </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/evaluate-statistics.jsonapi',
)

const semesterId = ref('')
const departmentId = ref('')
const searchType = ref('')

const searchTypeOptions = [
  { label: '学院统计', value: '1' },
  { label: '教师统计', value: '2' },
  { label: '课程教师', value: '3' },
  { label: '理论课程', value: '4' },
  { label: '实践课程', value: '5' },
  { label: '评教结果', value: '7' },
]

const columns: DataGridColumn[] = [
  { colKey: 'departmentName', title: '学院' },
  { colKey: 'totalScore', title: '总分' },
  { colKey: 'times', title: '人次' },
]

function search(): void {
  void reload({
    query: {
      'semester.id': semesterId.value || undefined,
      'department.id': departmentId.value || undefined,
      searchTypes: searchType.value || undefined,
    },
  })
}

onMounted(() => void reload())
</script>
