<template>
  <GridPage
    title="查询文字评教"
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
            <span class="query-field-label">开课院系</span>
            <t-input v-model="teachDepartId" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">是否确认</span>
            <t-select v-model="audited" :options="auditedOptions" placeholder="全部" clearable />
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
  '/admin/text-evaluation-search.jsonapi',
)

const semesterId = ref('')
const teachDepartId = ref('')
const audited = ref('')

const auditedOptions = [
  { label: '已确认', value: '1' },
  { label: '未确认', value: '0' },
]

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'teacherName', title: '教师姓名' },
  { colKey: 'contents', title: '评教内容' },
  { colKey: 'audited', title: '是否确认' },
]

function search(): void {
  void reload({
    query: {
      'semester.id': semesterId.value || undefined,
      'textEvaluation.clazz.teachDepart.id': teachDepartId.value || undefined,
      'textEvaluation.audited': audited.value || undefined,
    },
  })
}

onMounted(() => void reload())
</script>
