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
    @action="onAction"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">课程序号</span>
            <t-input v-model="crn" placeholder="请输入" clearable @enter="reload" />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程代码</span>
            <t-input
        v-model="courseCode"
        placeholder="请输入"
        clearable
        @enter="reload"
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程名称</span>
            <t-input
        v-model="courseName"
        placeholder="请输入"
        clearable
        @enter="reload"
      />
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
  '/admin/course-eval-search.jsonapi',
)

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

function search(): void {
  void reload({
    query: {
      'courseEvalStat.clazz.crn': crn.value || undefined,
      'courseEvalStat.course.code': courseCode.value || undefined,
      'courseEvalStat.course.name': courseName.value || undefined,
    },
  })
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'info' && row) {
    router.push(`/admin/course-eval-search/info?id=${row.id}`)
  }
}

onMounted(() => void reload())
</script>
