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
    @action="onAction"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">学生学号</span>
            <t-input v-model="studentCode" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">学生姓名</span>
            <t-input
        v-model="studentName"
        placeholder="请输入"
        clearable
        @enter="search"
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程序号</span>
            <t-input v-model="crn" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">课程名称</span>
            <t-input
        v-model="courseName"
        placeholder="请输入"
        clearable
        @enter="search"
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">教师姓名</span>
            <t-input
        v-model="teacherName"
        placeholder="请输入"
        clearable
        @enter="search"
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">是否有效</span>
            <t-select v-model="statType" placeholder="全部" clearable @change="search">
        <t-option key="1" label="有效" value="1" />
        <t-option key="0" label="无效" value="0" />
      </t-select>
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
const { rows, loading, error, page, reload, goto } = useListPath('/admin/evaluate-result.jsonapi')

const studentCode = ref('')
const studentName = ref('')
const crn = ref('')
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

const gridActions = [{ code: 'info', label: '查看', selection: 'one' as const }]

function search(): void {
  void reload({
    query: {
      'evaluateResult.student.code': studentCode.value || undefined,
      'evaluateResult.student.name': studentName.value || undefined,
      'evaluateResult.clazz.crn': crn.value || undefined,
      'evaluateResult.clazz.course.name': courseName.value || undefined,
      'evaluateResult.teacher.name': teacherName.value || undefined,
      statType: statType.value || undefined,
    },
  })
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'info' && row) {
    router.push(`/admin/evaluate-result/info?id=${row.id}`)
  }
}

onMounted(() => void reload())
</script>
