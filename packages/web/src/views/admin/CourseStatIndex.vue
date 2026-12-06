<template>
  <GridPage
    title="课程评教统计"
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
    <template #search>
      <label class="query-field">
        <span class="query-field-label">学年学期</span>
        <t-select v-model="semesterId" :options="semesterOptions" placeholder="全部" clearable />
      </label>
      <label class="query-field">
        <span class="query-field-label">课程序号</span>
        <t-input v-model="crn" placeholder="请输入" clearable />
      </label>
      <label class="query-field">
        <span class="query-field-label">课程代码</span>
        <t-input v-model="courseCode" placeholder="请输入" clearable />
      </label>
      <label class="query-field">
        <span class="query-field-label">课程名称</span>
        <t-input v-model="courseName" placeholder="请输入" clearable />
      </label>
      <label class="query-field">
        <span class="query-field-label">教师工号</span>
        <t-input v-model="teacherStaffCode" placeholder="请输入" clearable />
      </label>
      <label class="query-field">
        <span class="query-field-label">教师名称</span>
        <t-input v-model="teacherName" placeholder="请输入" clearable />
      </label>
      <label class="query-field">
        <span class="query-field-label">开课院系</span>
        <t-select v-model="departId" :options="departOptions" placeholder="全部" clearable />
      </label>
      <label class="query-field">
        <span class="query-field-label">课程大类</span>
        <t-select v-model="categoryId" :options="categoryOptions" placeholder="全部" clearable />
      </label>
      <label class="query-field">
        <span class="query-field-label">评价档次</span>
        <t-select v-model="gradeId" :options="gradeOptions" placeholder="全部" clearable />
      </label>
      <div class="query-actions">
        <t-button variant="outline" type="submit">查询</t-button>
      </div>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import { MessagePlugin } from 'tdesign-vue-next'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { apiClient } from '@/api/client'
import { exportForm } from '@/utils/download'

interface Option {
  label: string
  value: string
}

interface SemesterOption {
  id: string
  name?: string
  code?: string
  schoolYear?: string
  current?: boolean
}

const router = useRouter()
const { rows, loading, error, page, reload, goto } = useListPath('/admin/course-stat.jsonapi')

const semesterId = ref('')
const crn = ref('')
const courseCode = ref('')
const courseName = ref('')
const teacherStaffCode = ref('')
const teacherName = ref('')
const departId = ref('')
const categoryId = ref('')
const gradeId = ref('')
const exporting = ref(false)

const semesterOptions = ref<Option[]>([])
const departOptions = ref<Option[]>([])
const categoryOptions = ref<Option[]>([])
const gradeOptions = ref<Option[]>([])

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'teachDepartName', title: '开课院系' },
  { colKey: 'categoryName', title: '课程分类' },
  { colKey: 'teacherName', title: '教师姓名' },
  { colKey: 'score', title: '总得分' },
  { colKey: 'gradeName', title: '档次' },
  { colKey: 'departRank', title: '院系排名' },
  { colKey: 'schoolRank', title: '全校排名' },
  { colKey: 'tickets', title: '参评人数' },
]

const gridActions = [
  { code: 'info', label: '查看详情', selection: 'one' as const },
  { code: 'history', label: '教师历史', selection: 'one' as const },
  { code: 'export', label: '导出' },
]

function semesterLabel(s: SemesterOption): string {
  const year = s.schoolYear || ''
  const name = s.name || s.code || ''
  return year ? `${year}学年${name}学期` : String(name)
}

function toOptions(list: any[] | undefined): Option[] {
  return (list ?? []).map((x) => ({ label: String(x.name ?? x.label ?? x.id), value: String(x.id) }))
}

async function loadOptions(): Promise<void> {
  try {
    const list = await apiClient.getPlain<SemesterOption[]>('/admin/course-eval-search/semesters')
    semesterOptions.value = list.map((s) => ({ label: semesterLabel(s), value: String(s.id) }))
    const current = list.find((s) => s.current)
    if (current) semesterId.value = String(current.id)
  } catch {
    semesterOptions.value = []
  }
  try {
    const doc = await apiClient.get('/admin/course-stat/options.jsonapi')
    const data: any = Array.isArray(doc.data) ? undefined : doc.data
    departOptions.value = toOptions(data?.departments)
    categoryOptions.value = toOptions(data?.categories)
    gradeOptions.value = toOptions(data?.grades)
  } catch {
    departOptions.value = []
    categoryOptions.value = []
    gradeOptions.value = []
  }
}

function search(): void {
  void reload({
    query: {
      'courseEvalStat.semester.id': semesterId.value || undefined,
      'courseEvalStat.crn': crn.value || undefined,
      'courseEvalStat.course.code': courseCode.value || undefined,
      'courseEvalStat.course.name': courseName.value || undefined,
      'courseEvalStat.teacher.staff.code': teacherStaffCode.value || undefined,
      'courseEvalStat.teacher.name': teacherName.value || undefined,
      'courseEvalStat.teachDepart.id': departId.value || undefined,
      'courseEvalStat.category.id': categoryId.value || undefined,
      'courseEvalStat.grade.id': gradeId.value || undefined,
    },
  })
}

async function exportData(): Promise<void> {
  exporting.value = true
  try {
    await exportForm('/admin/course-stat/export.jsonapi', {
      'courseEvalStat.semester.id': semesterId.value || undefined,
      'courseEvalStat.crn': crn.value || undefined,
      'courseEvalStat.course.code': courseCode.value || undefined,
      'courseEvalStat.course.name': courseName.value || undefined,
      'courseEvalStat.teacher.staff.code': teacherStaffCode.value || undefined,
      'courseEvalStat.teacher.name': teacherName.value || undefined,
      'courseEvalStat.teachDepart.id': departId.value || undefined,
      'courseEvalStat.category.id': categoryId.value || undefined,
      'courseEvalStat.grade.id': gradeId.value || undefined,
    }, '课程评教统计.xlsx')
  } catch (e) {
    MessagePlugin.error(e instanceof Error ? e.message : String(e))
  } finally {
    exporting.value = false
  }
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'info' && row) {
    router.push(`/admin/course-stat/info?id=${row.id}`)
  } else if (action.code === 'history' && row) {
    // 后端按教师历史查询，行属性 teacherId 由 WS 下发
    void router.push(`/admin/course-stat/history?teacher.id=${row.teacherId ?? row.id}`)
  } else if (action.code === 'export') {
    void exportData()
  }
}

onMounted(async () => {
  await loadOptions()
  await reload({
    query: { 'courseEvalStat.semester.id': semesterId.value || undefined },
  })
})
</script>
