<template>
  <GridPage
    title="任务-问卷评教结果统计"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    :actions="gridActions"
    @page-change="goto"
    @search="search"
    @action="onAction"
  >
    <template #actions>
      <t-button variant="outline" @click="openStat('/admin/course-eval-stat/department-choice-config')">
        院系任务评教比较
      </t-button>
      <t-button variant="outline" @click="openStat('/admin/course-eval-stat/dep-history-stat')">
        学院历史评教
      </t-button>
      <t-button variant="outline" @click="openStat('/admin/course-eval-stat/history-college-stat')">
        学校任务评教历史汇总
      </t-button>
      <t-button variant="outline" @click="openStat('/admin/course-eval-stat/college-group-item-info')">
        学校任务评教分项汇总
      </t-button>
      <t-button theme="primary" @click="openStat('/admin/course-eval-stat/stat-home')">
        初始化/重新统计
      </t-button>
    </template>
    <template #search>
          <label class="query-field">
            <span class="query-field-label">学年学期</span>
            <t-input v-model="semesterId" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">开课院系</span>
            <t-select v-model="departmentId" :options="departOptions" placeholder="全部" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程序号</span>
            <t-input v-model="crn" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程代码</span>
            <t-input
        v-model="courseCode"
        placeholder="请输入"
        clearable
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程名称</span>
            <t-input
        v-model="courseName"
        placeholder="请输入"
        clearable
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师工号</span>
            <t-input
        v-model="teacherStaffCode"
        placeholder="请输入"
        clearable
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师姓名</span>
            <t-input
        v-model="teacherName"
        placeholder="请输入"
        clearable
      />
          </label>
          <div class="query-actions">
            <t-button variant="outline" type="submit">查询</t-button>
          </div>
        </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { apiClient } from '@/api/client'

const route = useRoute()
const router = useRouter()
const { rows, loading, error, page, reload, goto } = useListPath('/admin/course-eval-stat.jsonapi')

const semesterId = ref(String(route.query['semester.id'] ?? ''))
const departmentId = ref('')
const departOptions = ref<{ label: string; value: string }[]>([])
const crn = ref('')
const courseCode = ref('')
const courseName = ref('')
const teacherStaffCode = ref('')
const teacherName = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'teachDepartShortName', title: '开课院系' },
  { colKey: 'teacherStaffCode', title: '教师工号' },
  { colKey: 'teacherName', title: '教师姓名' },
  { colKey: 'score', title: '分数' },
  { colKey: 'schoolRank', title: '全校排名' },
  { colKey: 'departRank', title: '院系排名' },
]

const gridActions = [
  { code: 'info', label: '查看详情', selection: 'one' as const },
  { code: 'history', label: '教师历史评教', selection: 'one' as const },
]

function search(): void {
  void reload({
    query: {
      'semester.id': semesterId.value || undefined,
      'department.id': departmentId.value || undefined,
      'courseEvalStat.clazz.crn': crn.value || undefined,
      'courseEvalStat.clazz.course.code': courseCode.value || undefined,
      'courseEvalStat.clazz.course.name': courseName.value || undefined,
      'courseEvalStat.teacher.staff.code': teacherStaffCode.value || undefined,
      'courseEvalStat.teacher.name': teacherName.value || undefined,
    },
  })
}

function statQuery(): Record<string, string> {
  const query: Record<string, string> = {}
  if (semesterId.value) query['semester.id'] = semesterId.value
  if (departmentId.value) query['department.id'] = departmentId.value
  return query
}

function openStat(path: string): void {
  void router.push({ path, query: statQuery() })
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'info' && row) {
    router.push(`/admin/course-eval-search/info?id=${row.id}`)
  } else if (action.code === 'history' && row) {
    router.push(`/admin/course-eval-stat/evaluate-teach-history?id=${row.id}`)
  }
}

onMounted(async () => {
  try {
    const doc = await apiClient.get('/admin/evaluate-statistics/options.jsonapi')
    const data: any = Array.isArray(doc.data) ? undefined : doc.data
    departOptions.value = (data?.departments ?? []).map((item: any) => ({
      label: String(item.name ?? item.id),
      value: String(item.id),
    }))
  } catch {
    departOptions.value = []
  }
  search()
})
</script>
