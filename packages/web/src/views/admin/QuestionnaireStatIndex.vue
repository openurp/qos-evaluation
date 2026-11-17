<template>
  <GridPage
    title="课程问卷管理"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    :actions="gridActions"
    @page-change="goto"
    @action="onAction"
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
          <div class="query-actions">
            <t-button variant="outline" @click="search">查询</t-button>
          </div>
        </template>
    <template #actions>
      <t-button theme="primary" @click="departStat">各院系评教比较</t-button>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/questionnaire-stat.jsonapi',
)

const semesterId = ref('')
const crn = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'teachDepartName', title: '开课院系' },
  { colKey: 'teacherName', title: '任课教师' },
  { colKey: 'validTickets', title: '有效票数' },
  { colKey: 'score', title: '总评' },
]

const gridActions = [
  { code: 'addDetail', label: '添加明细', selection: 'one' as const },
  { code: 'addStat', label: '添加统计', selection: 'one' as const },
  { code: 'modifyTeacher', label: '更改教师', selection: 'one' as const },
]

function search(): void {
  void reload({
    query: { 'semester.id': semesterId.value || undefined, 'clazz.crn': crn.value || undefined },
  })
}

function departStat(): void {
  void router.push('/admin/questionnaire-stat/depart-distribute-stat')
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  const id = row ? `?id=${row.id}` : ''
  if (action.code === 'addDetail') {
    void router.push(`/admin/questionnaire-stat/add-detail-evaluate-info${id}`)
  } else if (action.code === 'addStat') {
    void router.push(`/admin/questionnaire-stat/add-statistic-evaluate-info${id}`)
  } else if (action.code === 'modifyTeacher') {
    void router.push(`/admin/questionnaire-stat/modify-teacher${id}`)
  }
}

onMounted(() => void reload())
</script>
