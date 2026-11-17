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
    @action="onAction"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">学年学期</span>
            <t-input v-model="semesterId" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师姓名</span>
            <t-input v-model="teacher" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程类别</span>
            <t-input v-model="courseTypeId" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">开课院系</span>
            <t-input v-model="teachDepartId" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">评教方式</span>
            <t-select v-model="evaluateByTeacher" :options="methodOptions" placeholder="全部" clearable />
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
  '/admin/questionnaire-clazz.jsonapi',
)

const semesterId = ref('')
const teacher = ref('')
const courseTypeId = ref('')
const teachDepartId = ref('')
const evaluateByTeacher = ref('')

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
      teacher: teacher.value || undefined,
      'questionnaireClazz.clazz.courseType.id': courseTypeId.value || undefined,
      'questionnaireClazz.clazz.teachDepart.id': teachDepartId.value || undefined,
      'questionnaireClazz.evaluateByTeacher': evaluateByTeacher.value || undefined,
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

onMounted(() => void reload())
</script>
