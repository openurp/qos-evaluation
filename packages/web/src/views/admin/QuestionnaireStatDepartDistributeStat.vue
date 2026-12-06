<template>
  <GridPage
    title="院系课程评教详情"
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
            <span class="query-field-label">学年学期</span>
            <t-input v-model="semesterId" placeholder="请输入" clearable />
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

const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/questionnaire-stat/depart-distribute-stat.jsonapi',
)

const semesterId = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'departmentName', title: '院系名称' },
  { colKey: 'totalCount', title: '总数' },
  { colKey: 'averageScore', title: '平均分' },
]

function search(): void {
  void reload({ query: { 'semester.id': semesterId.value || undefined } })
}

onMounted(() => void reload())
</script>
