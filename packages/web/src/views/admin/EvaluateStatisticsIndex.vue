<template>
  <GridPage
    title="评教统计"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    :actions="gridActions"
    @page-change="goto"
    @action="onAction"
    @search="search"
  >
    <template v-if="schoolAverage" #summary>
      <span class="data-header-note">学校总分加权平均分：{{ schoolAverage }}</span>
    </template>
    <template #search>
          <label class="query-field">
            <span class="query-field-label">学年学期</span>
            <t-input v-model="semesterId" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">院系</span>
            <t-select v-model="departmentId" :options="departOptions" placeholder="全部" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">所用问卷</span>
            <t-select v-model="questionnaireId" :options="questionnaireOptions" placeholder="全部" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">查看类型</span>
            <t-select
        v-model="searchType"
        :options="searchTypeOptions"
        placeholder="全部"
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
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import { MessagePlugin } from 'tdesign-vue-next'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { useScoreColumns } from '@/composables/useScoreColumns'
import { useStatFilters } from '@/composables/useStatFilters'
import { apiClient } from '@/api/client'
import { exportForm } from '@/utils/download'

interface Option {
  label: string
  value: string
}

const router = useRouter()
const { textQuery } = useStatFilters()

const { rows, meta, loading, error, page, reload, goto } = useListPath(
  '/admin/evaluate-statistics.jsonapi',
)

const semesterId = ref(textQuery('semester.id') ?? '')
const departmentId = ref(textQuery('department.id') ?? '')
const questionnaireId = ref(textQuery('questionnaire.id') ?? '')
const searchType = ref('')
const exporting = ref(false)
const departOptions = ref<Option[]>([])
const questionnaireOptions = ref<Option[]>([])

const searchTypeOptions = [
  { label: '学院统计', value: '1' },
  { label: '教师统计', value: '2' },
  { label: '课程教师', value: '3' },
  { label: '理论课程', value: '4' },
  { label: '实践课程', value: '5' },
  { label: '评教结果', value: '7' },
]

const questionColumns = useScoreColumns(meta, 'questions', 'q_')
const baseColumns: DataGridColumn[] = [
  { colKey: 'departmentName', title: '学院' },
  { colKey: 'totalScore', title: '总分' },
  { colKey: 'times', title: '人次' },
]
const columns = computed<DataGridColumn[]>(() => [...baseColumns, ...questionColumns.value])
const schoolAverage = computed(() => {
  const value = meta.value?.totalAverage
  return typeof value === 'number' ? value : ''
})

const gridActions = [{ code: 'export', label: '导出' }]

function onAction(action: { code: string }): void {
  if (action.code === 'export') void exportData()
}

function search(): void {
  const type = searchType.value
  if (type && type !== '1') {
    const path = DETAIL_ROUTES[type]
    if (path) {
      void router.push({
        path,
        query: {
          'semester.id': semesterId.value || undefined,
          'department.id': departmentId.value || undefined,
          'questionnaire.id': questionnaireId.value || undefined,
          courseType: type === '4' || type === '5' ? type : undefined,
        },
      })
      return
    }
  }
  void reload({
    query: {
      'semester.id': semesterId.value || undefined,
      'department.id': departmentId.value || undefined,
      'questionnaire.id': questionnaireId.value || undefined,
    },
  })
}

async function exportData(): Promise<void> {
  exporting.value = true
  try {
    await exportForm('/admin/evaluate-statistics/export.jsonapi', {
      'semester.id': semesterId.value || undefined,
      'department.id': departmentId.value || undefined,
      'questionnaire.id': questionnaireId.value || undefined,
    }, '学院评教统计.xlsx')
  } catch (e) {
    MessagePlugin.error(e instanceof Error ? e.message : String(e))
  } finally {
    exporting.value = false
  }
}

const DETAIL_ROUTES: Record<string, string> = {
  '2': '/admin/evaluate-statistics/teacher-evaluate',
  '3': '/admin/evaluate-statistics/lesson-tea-evaluate',
  '4': '/admin/evaluate-statistics/course-type-evaluate',
  '5': '/admin/evaluate-statistics/course-type-evaluate',
  '6': '/admin/evaluate-statistics/evaluate-historys',
  '7': '/admin/evaluate-statistics/stu-evaluate-results',
}

function toOptions(list: any[] | undefined): Option[] {
  return (list ?? []).map((x) => ({ label: String(x.name ?? x.label ?? x.id), value: String(x.id) }))
}

async function loadOptions(): Promise<void> {
  try {
    const doc = await apiClient.get('/admin/evaluate-statistics/options.jsonapi')
    const data: any = Array.isArray(doc.data) ? undefined : doc.data
    departOptions.value = toOptions(data?.departments)
    questionnaireOptions.value = toOptions(data?.questionnaires)
  } catch {
    departOptions.value = []
    questionnaireOptions.value = []
  }
}

onMounted(async () => {
  await loadOptions()
  search()
})
</script>
