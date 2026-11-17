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
            <span class="query-field-label">课程序号</span>
            <t-input v-model="crn" placeholder="请输入" clearable @enter="search" />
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
  '/admin/evaluate-statistics/lesson-tea-evaluate.jsonapi',
)

const crn = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'rank', title: '当前排名' },
  { colKey: 'teachDepartName', title: '开课院系' },
  { colKey: 'teacherName', title: '姓名' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'validTickets', title: '有效票数' },
  { colKey: 'totalScore', title: '总评' },
]

function search(): void {
  void reload({ query: { crn: crn.value || undefined } })
}

onMounted(() => void reload())
</script>
