<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">初始有效结果</h2>
    </div>

    <div class="query-form">
      <t-input v-model="semesterId" placeholder="学年学期" clearable style="width: 160px" />
      <t-button variant="outline" @click="search">查询</t-button>
    </div>

    <div class="grid-card">
      <DataGrid row-key="id" :data="rows" :columns="columns" :loading="loading" />
      <div v-if="error" class="empty-tip">{{ error }}</div>
      <div v-else-if="!loading && rows.length === 0" class="empty-tip">暂无数据</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { DataGrid, type DataGridColumn } from '@beangle/bui-vue'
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
