<template>
  <GridPage
    title="任务-问卷评教结果"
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
            <t-select v-model="semesterId" placeholder="全部" clearable>
              <t-option
                v-for="s in semesters"
                :key="s.id"
                :label="s.label"
                :value="s.id"
              />
            </t-select>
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

const router = useRouter()
const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/course-eval-search.jsonapi',
)

const semesters = ref<{ id: string; label: string }[]>([])
/** 有值=按学期过滤；undefined=不传=查全部。首次进入由 loadSemesters 显式选中当前学期。 */
const semesterId = ref<string | undefined>(undefined)
const crn = ref('')
const courseCode = ref('')
const courseName = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'teacherName', title: '教师姓名' },
  { colKey: 'teacherStaffCode', title: '教师工号' },
  { colKey: 'avgScore', title: '教师任务得分' },
  { colKey: 'schoolRank', title: '全校排名' },
  { colKey: 'departRank', title: '院系排名' },
]

const gridActions = [{ code: 'info', label: '查看', selection: 'one' as const }]

function semesterLabel(s: SemesterOption): string {
  const year = s.schoolYear || ''
  const name = s.name || s.code
  return year ? `${year}学年${name}学期` : name
}

async function loadSemesters(): Promise<void> {
  try {
    const list = await apiClient.getPlain<SemesterOption[]>('/admin/course-eval-search/semesters')
    semesters.value = list.map((s) => ({ id: s.id, label: semesterLabel(s) }))
    const current = list.find((s) => s.current)
    // 默认当前学期（与旧 FTL value=currentSemester 一致）；未传时后端也会兜底
    if (current) semesterId.value = current.id
  } catch {
    // 学期列表失败不阻断查询：后端仍会按当前学期兜底
    semesters.value = []
  }
}

function buildQuery(): Record<string, string | undefined> {
  return {
    'semester.id': semesterId.value,
    'courseEvalStat.clazz.crn': crn.value || undefined,
    'courseEvalStat.course.code': courseCode.value || undefined,
    'courseEvalStat.course.name': courseName.value || undefined,
  }
}

function search(): void {
  void reload({ query: buildQuery() })
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'info' && row) {
    router.push(`/admin/course-eval-search/info?id=${row.id}`)
  }
}

onMounted(async () => {
  await loadSemesters()
  void reload({ query: buildQuery() })
})
</script>
