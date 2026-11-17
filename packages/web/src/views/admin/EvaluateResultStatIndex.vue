<template>
  <GridPage
    title="评教统计结果"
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
            <span class="query-field-label">选课号</span>
            <t-input v-model="crn" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程名称</span>
            <t-input
        v-model="courseName"
        placeholder="请输入"
        clearable
        @enter="search"
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师工号</span>
            <t-input
        v-model="teacherStaffCode"
        placeholder="请输入"
        clearable
        @enter="search"
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师名称</span>
            <t-input
        v-model="teacherName"
        placeholder="请输入"
        clearable
        @enter="search"
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">回收率(0~1之间)</span>
            <t-input v-model="regainLower" placeholder="请输入" clearable @enter="search" />
          </label>
          <div class="query-actions">
            <t-button variant="outline" @click="search">查询</t-button>
          </div>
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
  '/admin/evaluate-result-stat.jsonapi',
)

const crn = ref('')
const courseName = ref('')
const teacherStaffCode = ref('')
const teacherName = ref('')
const regainLower = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'semesterName', title: '学期' },
  { colKey: 'clazzCrn', title: '选课号' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'teacherStaffCode', title: '教师工号' },
  { colKey: 'teacherName', title: '教师姓名' },
  { colKey: 'departName', title: '院系名称' },
  { colKey: 'questionnaireName', title: '问卷名称' },
  { colKey: 'validTickets', title: '问卷数' },
  { colKey: 'release', title: '选课人数' },
  { colKey: 'totalScore', title: '总分' },
  { colKey: 'addScore', title: '附加问题分值' },
]

const gridActions = [{ code: 'info', label: '查看', selection: 'one' as const }]

function search(): void {
  void reload({
    query: {
      'questionnaireStat.clazz.crn': crn.value || undefined,
      'questionnaireStat.clazz.course.name': courseName.value || undefined,
      'questionnaireStat.teacher.staff.code': teacherStaffCode.value || undefined,
      'questionnaireStat.teacher.name': teacherName.value || undefined,
      regainLower: regainLower.value || undefined,
    },
  })
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'info' && row) {
    router.push(`/admin/evaluate-result-stat/info?id=${row.id}`)
  }
}

onMounted(() => void reload())
</script>
