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
    @search="search"
    @action="onAction"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">学年学期</span>
            <t-select v-model="semesterIds" :options="semesterOptions" multiple placeholder="全部" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">选课号</span>
            <t-input v-model="crn" placeholder="请输入" clearable />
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
            <span class="query-field-label">教师名称</span>
            <t-input
        v-model="teacherName"
        placeholder="请输入"
        clearable
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">回收率(0~1之间)</span>
            <t-input v-model="regainLower" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">开课院系</span>
            <t-select v-model="teachDepartId" :options="departOptions" placeholder="全部" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师院系</span>
            <t-select v-model="teacherDepartId" :options="departOptions" placeholder="全部" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">培养层次</span>
            <t-select v-model="educationId" :options="educationOptions" placeholder="全部" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">问卷类型</span>
            <t-select v-model="questionnaireId" :options="questionnaireOptions" placeholder="全部" clearable />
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
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { apiClient } from '@/api/client'

interface SemesterOption {
  id: string
  code: string
  name: string
  schoolYear: string
  current: boolean
}

interface Option {
  label: string
  value: string
}

const router = useRouter()
const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/evaluate-result-stat.jsonapi',
)

const crn = ref('')
const courseName = ref('')
const teacherStaffCode = ref('')
const teacherName = ref('')
const regainLower = ref('')
const semesterIds = ref<string[]>([])
const teachDepartId = ref('')
const teacherDepartId = ref('')
const educationId = ref('')
const questionnaireId = ref('')
const semesterOptions = ref<Option[]>([])
const departOptions = ref<Option[]>([])
const educationOptions = ref<Option[]>([])
const questionnaireOptions = ref<Option[]>([])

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
      semesterIds: semesterIds.value.length > 0 ? semesterIds.value.join(',') : undefined,
      'questionnaireStat.clazz.crn': crn.value || undefined,
      'questionnaireStat.clazz.course.name': courseName.value || undefined,
      'questionnaireStat.teacher.staff.code': teacherStaffCode.value || undefined,
      'questionnaireStat.teacher.name': teacherName.value || undefined,
      regainLower: regainLower.value || undefined,
      'questionnaireStat.teachDepart.id': teachDepartId.value || undefined,
      'questionnaireStat.teacherDepart.id': teacherDepartId.value || undefined,
      'questionnaireStat.course.levels.level.id': educationId.value || undefined,
      questionnaireId: questionnaireId.value || undefined,
    },
  })
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'info' && row) {
    router.push(`/admin/evaluate-result-stat/info?id=${row.id}`)
  }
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
    if (current) semesterIds.value = [String(current.id)]
  } catch {
    semesterOptions.value = []
  }
  try {
    const doc = await apiClient.get('/admin/evaluate-result-stat/options.jsonapi')
    const data: any = Array.isArray(doc.data) ? undefined : doc.data
    departOptions.value = toOptions(data?.departments)
    educationOptions.value = toOptions(data?.educations)
    questionnaireOptions.value = toOptions(data?.questionnaires)
  } catch {
    departOptions.value = []
    educationOptions.value = []
    questionnaireOptions.value = []
  }
}

onMounted(async () => {
  await loadOptions()
  search()
})
</script>
