<template>
  <GridPage
    title="评教结果管理"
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
            <span class="query-field-label">学生学号</span>
            <t-input v-model="studentCode" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">学生姓名</span>
            <t-input
        v-model="studentName"
        placeholder="请输入"
        clearable
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">学生年级</span>
            <t-input v-model="studentGrade" placeholder="请输入" clearable />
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
            <t-input
        v-model="courseName"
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
          <label class="query-field">
            <span class="query-field-label">是否有效</span>
            <t-select v-model="statType" placeholder="全部" clearable>
        <t-option key="1" label="有效" value="1" />
        <t-option key="0" label="无效" value="0" />
      </t-select>
          </label>
          <div class="query-actions">
            <t-button variant="outline" type="submit">查询</t-button>
          </div>
        </template>
    <div v-if="message" class="empty-tip">{{ message }}</div>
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
const { rows, loading, error, page, reload, goto } = useListPath('/admin/evaluate-result.jsonapi')

const semesters = ref<{ id: string; label: string }[]>([])
const semesterId = ref<string | undefined>(undefined)
const studentCode = ref('')
const studentName = ref('')
const studentGrade = ref('')
const crn = ref('')
const courseCode = ref('')
const courseName = ref('')
const teacherName = ref('')
const statType = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'crn', title: '课程序号' },
  { colKey: 'courseCode', title: '课程代码' },
  { colKey: 'courseName', title: '课程名称' },
  { colKey: 'studentCode', title: '学生学号' },
  { colKey: 'studentName', title: '学生姓名' },
  { colKey: 'teacherName', title: '教师姓名' },
  { colKey: 'score', title: '分数' },
  { colKey: 'evaluateAt', title: '评教时间' },
  { colKey: 'statType', title: '是否有效' },
]

const gridActions = [
  { code: 'info', label: '查看', selection: 'one' as const },
  { code: 'setValid', label: '置为有效', selection: 'oneOrMore' as const },
  { code: 'setInvalid', label: '置为无效', selection: 'oneOrMore' as const },
  { code: 'changeToInvalid', label: '违纪置无效' },
]

const message = ref('')

function search(): void {
  void reload({
    query: {
      'semester.id': semesterId.value || undefined,
      'evaluateResult.student.code': studentCode.value || undefined,
      'evaluateResult.student.name': studentName.value || undefined,
      'evaluateResult.student.state.grade.name': studentGrade.value || undefined,
      'evaluateResult.clazz.crn': crn.value || undefined,
      'evaluateResult.clazz.course.code': courseCode.value || undefined,
      'evaluateResult.clazz.course.name': courseName.value || undefined,
      'evaluateResult.teacher.name': teacherName.value || undefined,
      statType: statType.value || undefined,
    },
  })
}

async function onAction(
  action: { code: string },
  row?: Record<string, unknown>,
  selectedRows?: Record<string, unknown>[],
) {
  message.value = ''
  if (action.code === 'info' && row) {
    router.push(`/admin/evaluate-result/info?id=${row.id}`)
    return
  }
  if (action.code === 'setValid' || action.code === 'setInvalid') {
    const rows = selectedRows && selectedRows.length > 0 ? selectedRows : row ? [row] : []
    const ids = rows.map((item) => String(item.id)).filter(Boolean)
    if (ids.length === 0) {
      message.value = '请选择记录'
      return
    }
    const body = new URLSearchParams()
    body.set('ids', ids.join(','))
    body.set('isEvaluate', action.code === 'setValid' ? '1' : '0')
    const doc = await apiClient.postForm('/admin/evaluate-result/update-state.jsonapi', body)
    message.value = String((doc as any)?.meta?.message ?? '操作完成')
    await reload()
    return
  }
  if (action.code === 'changeToInvalid') {
    const body = new URLSearchParams()
    if (semesterId.value) body.set('semester.id', semesterId.value)
    const doc = await apiClient.postForm('/admin/evaluate-result/change-to-invalid.jsonapi', body)
    message.value = String((doc as any)?.meta?.message ?? '操作完成')
    await reload()
  }
}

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
    if (current) semesterId.value = current.id
  } catch {
    semesters.value = []
  }
}

onMounted(async () => {
  await loadSemesters()
  void reload()
})
</script>
