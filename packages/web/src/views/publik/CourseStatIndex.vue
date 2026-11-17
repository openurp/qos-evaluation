<template>
  <GridPage
    title="课程评教统计"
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
            <t-input v-model="search.crn" placeholder="请输入" clearable @enter="searchNow" />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程代码</span>
            <t-input v-model="search.code" placeholder="请输入" clearable @enter="searchNow" />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程名称</span>
            <t-input v-model="search.name" placeholder="请输入" clearable @enter="searchNow" />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师姓名</span>
            <t-input v-model="search.teacher" placeholder="请输入" clearable @enter="searchNow" />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程大类</span>
            <t-select
        v-model="search.category"
        :options="categoryOptions"
        placeholder="全部"
        clearable
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">评价档次</span>
            <t-select
        v-model="search.grade"
        :options="gradeOptions"
        placeholder="全部"
        clearable
      />
          </label>
          <div class="query-actions">
            <t-button variant="outline" @click="searchNow">查询</t-button>
          </div>
        </template>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive } from 'vue'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useList } from '@/composables/useList'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/public/course-stats.jsonapi'

const search = reactive({ crn: '', code: '', name: '', teacher: '', category: '', grade: '' })

function buildQuery(): Record<string, string> {
  const query: Record<string, string> = {}
  if (search.crn) query['courseEvalStat.crn'] = search.crn
  if (search.code) query['courseEvalStat.course.code'] = search.code
  if (search.name) query['courseEvalStat.course.name'] = search.name
  if (search.teacher) query['courseEvalStat.teacher.name'] = search.teacher
  if (search.category) query['courseEvalStat.category.id'] = search.category
  if (search.grade) query['courseEvalStat.grade.id'] = search.grade
  return query
}

const { rows, loading, error, page, reload, goto } = useList((params) =>
  apiClient.get(API, { ...params, query: buildQuery() }),
)

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

function distinct(pick: (row: Row) => string): { label: string; value: string }[] {
  const seen = new Map<string, string>()
  for (const row of rows.value as Row[]) {
    const label = pick(row)
    if (label && !seen.has(label)) seen.set(label, label)
  }
  return [...seen.entries()].map(([value, label]) => ({ label, value }))
}

const categoryOptions = computed(() => distinct((row) => text(row.category?.name ?? row['category.name'])))
const gradeOptions = computed(() => distinct((row) => text(row.grade?.name ?? row['grade.name'])))

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号', width: 90 },
  { colKey: 'course.code', title: '课程代码', width: 110 },
  { colKey: 'course.name', title: '课程名称', minWidth: 220 },
  { colKey: 'teachDepart.name', title: '开课院系', minWidth: 160 },
  { colKey: 'category.name', title: '课程分类', minWidth: 160 },
  { colKey: 'grade.name', title: '档次', width: 80 },
]

function searchNow(): void {
  page.pageNumber = 1
  void reload()
}

onMounted(() => void reload())
</script>
