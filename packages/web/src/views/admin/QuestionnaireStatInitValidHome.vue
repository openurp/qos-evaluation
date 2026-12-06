<template>
  <GridPage title="初始有效结果" :rows="rows" :columns="columns" :loading="loading" :error="error" @search="search">
    <template #search>
      <label class="query-field">
        <span class="query-field-label">学年学期</span>
        <t-input v-model="semesterId" placeholder="学年学期" clearable />
      </label>
      <div class="query-actions">
        <t-button variant="outline" type="submit">查询</t-button>
      </div>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

const { rows, loading, error, reload } = useListPath(
  '/admin/questionnaire-stat/init-valid-home.jsonapi',
)

const semesterId = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'teacherName', title: '任课教师' },
  { colKey: 'validTickets', title: '有效票数' },
  { colKey: 'score', title: '总评' },
]

function search(): void {
  void reload({ query: { 'semester.id': semesterId.value || undefined } })
}

onMounted(() => void reload())
</script>
