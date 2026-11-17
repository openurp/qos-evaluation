<template>
  <GridPage
    title="课程问卷列表"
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
          <label class="query-field">
            <span class="query-field-label">课程名称</span>
            <t-input v-model="courseName" placeholder="请输入" clearable @enter="search" />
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
  '/admin/questionnaire-clazz/clazz-list.jsonapi',
)

const crn = ref('')
const courseName = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'courseTypeName', title: '课程类别' },
  { colKey: 'teachDepartName', title: '开课院系' },
  { colKey: 'teachers', title: '任课教师' },
]

function search(): void {
  void reload({
    query: { 'clazz.crn': crn.value || undefined, 'clazz.course.name': courseName.value || undefined },
  })
}

onMounted(() => void reload())
</script>
