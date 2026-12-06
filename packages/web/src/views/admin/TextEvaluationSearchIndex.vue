<template>
  <GridPage
    title="查询文字评教"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
    @search="search"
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
            <span class="query-field-label">教师姓名</span>
            <t-input v-model="teacherName" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">开课院系</span>
            <t-select v-model="teachDepartId" :options="departOptions" placeholder="全部" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">是否确认</span>
            <t-select v-model="audited" :options="auditedOptions" placeholder="全部" clearable />
          </label>
          <div class="query-actions">
            <t-button variant="outline" type="submit">查询</t-button>
          </div>
        </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { apiClient } from '@/api/client'

interface Option {
  label: string
  value: string
}

interface SemesterOption {
  id: string
  code: string
  name: string
  schoolYear: string
  current: boolean
}

const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/text-evaluation-search.jsonapi',
)

const semesterId = ref('')
const crn = ref('')
const courseCode = ref('')
const courseName = ref('')
const teacherStaffCode = ref('')
const teacherName = ref('')
const teachDepartId = ref('')
const audited = ref('')
const semesterOptions = ref<Option[]>([])
const departOptions = ref<Option[]>([])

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
      'textEvaluation.clazz.crn': crn.value || undefined,
      'textEvaluation.clazz.course.code': courseCode.value || undefined,
      'textEvaluation.clazz.course.name': courseName.value || undefined,
      'textEvaluation.teacher.staff.code': teacherStaffCode.value || undefined,
      'textEvaluation.teacher.name': teacherName.value || undefined,
      'textEvaluation.clazz.teachDepart.id': teachDepartId.value || undefined,
      'textEvaluation.audited': audited.value || undefined,
    },
  })
}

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
    const doc = await apiClient.get('/admin/text-evaluation-search/options.jsonapi')
    const data: any = Array.isArray(doc.data) ? undefined : doc.data
    departOptions.value = toOptions(data?.departments)
  } catch {
    departOptions.value = []
  }
}

onMounted(async () => {
  await loadOptions()
  void reload()
})
</script>
