<template>
  <GridPage
    title="课程问卷"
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
            <span class="query-field-label">教师姓名</span>
            <t-input v-model="teacher" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程类别</span>
            <t-select v-model="courseTypeId" :options="courseTypeOptions" placeholder="全部" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">开课院系</span>
            <t-select v-model="teachDepartId" :options="departOptions" placeholder="全部" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">评教方式</span>
            <t-select v-model="evaluateByTeacher" :options="methodOptions" placeholder="全部" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">使用问卷</span>
            <t-select v-model="questionnaireId" :options="questionnaireOptions" placeholder="有问卷(所有)" clearable />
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

const router = useRouter()
const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/questionnaire-clazz.jsonapi',
)

const semesterId = ref('')
const crn = ref('')
const courseCode = ref('')
const courseName = ref('')
const teacher = ref('')
const courseTypeId = ref('')
const teachDepartId = ref('')
const evaluateByTeacher = ref('')
const questionnaireId = ref('')
const semesterOptions = ref<Option[]>([])
const courseTypeOptions = ref<Option[]>([])
const departOptions = ref<Option[]>([])
const questionnaireOptions = ref<Option[]>([])

const methodOptions = [
  { label: '教师评教', value: '1' },
  { label: '课程评教', value: '0' },
]

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'courseTypeName', title: '课程类别' },
  { colKey: 'questionnaireDescription', title: '使用问卷描述' },
  { colKey: 'evaluateByTeacher', title: '评教方式' },
  { colKey: 'teachDepartName', title: '开课院系' },
  { colKey: 'teachers', title: '任课教师' },
]

const gridActions = [{ code: 'clazzList', label: '课程问卷列表', selection: 'one' as const }]

function search(): void {
  void reload({
    query: {
      'semester.id': semesterId.value || undefined,
      'questionnaireClazz.clazz.crn': crn.value || undefined,
      'questionnaireClazz.clazz.course.code': courseCode.value || undefined,
      'questionnaireClazz.clazz.course.name': courseName.value || undefined,
      teacher: teacher.value || undefined,
      'questionnaireClazz.clazz.courseType.id': courseTypeId.value || undefined,
      'questionnaireClazz.clazz.teachDepart.id': teachDepartId.value || undefined,
      'questionnaireClazz.evaluateByTeacher': evaluateByTeacher.value || undefined,
      'questionnaire.id': questionnaireId.value || '-1',
    },
  })
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'clazzList') {
    void router.push(
      row ? `/admin/questionnaire-clazz/clazz-list?id=${row.id}` : '/admin/questionnaire-clazz/clazz-list',
    )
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
    if (current) semesterId.value = String(current.id)
  } catch {
    semesterOptions.value = []
  }
  try {
    const doc = await apiClient.get('/admin/questionnaire-clazz/options.jsonapi')
    const data: any = Array.isArray(doc.data) ? undefined : doc.data
    questionnaireOptions.value = toOptions(data?.questionnaires)
    courseTypeOptions.value = toOptions(data?.courseTypes)
    departOptions.value = toOptions(data?.departments)
  } catch {
    questionnaireOptions.value = []
    courseTypeOptions.value = []
    departOptions.value = []
  }
}

onMounted(async () => {
  await loadOptions()
  void reload()
})
</script>
