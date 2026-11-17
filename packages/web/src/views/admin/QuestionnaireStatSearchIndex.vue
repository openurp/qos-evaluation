<template>
  <GridPage
    title="课程问卷管理"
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
            <span class="query-field-label">课程序号</span>
            <t-input v-model="crn" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">开课院系</span>
            <t-input v-model="teachDepartId" placeholder="请输入" clearable @enter="search" />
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
  '/admin/questionnaire-stat-search.jsonapi',
)

const semesterId = ref('')
const crn = ref('')
const teachDepartId = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'teachDepartName', title: '开课院系' },
  { colKey: 'teacherName', title: '任课教师' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'validTickets', title: '有效票数' },
  { colKey: 'score', title: '总评' },
]

function search(): void {
  void reload({
    query: {
      'semester.id': semesterId.value || undefined,
      'clazz.crn': crn.value || undefined,
      'clazz.teachDepart.id': teachDepartId.value || undefined,
    },
  })
}

onMounted(() => void reload())
</script>
