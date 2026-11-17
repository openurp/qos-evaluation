<template>
  <GridPage
    title="院系-问卷评教结果统计"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    :actions="gridActions"
    @page-change="goto"
    @action="onAction"
  >
    <template #actions>
      <t-button variant="outline" @click="router.push('/admin/depart-eval-stat/school-stat')">
        学校问卷评教总分统计
      </t-button>
      <t-button theme="primary" @click="router.push('/admin/depart-eval-stat/stat-home')">
        初始化/重新统计
      </t-button>
    </template>
    <template #search>
          <label class="query-field">
            <span class="query-field-label">学年学期</span>
            <t-input v-model="semester" placeholder="请输入" clearable @enter="search" />
          </label>
          <label class="query-field">
            <span class="query-field-label">开课院系</span>
            <t-input
        v-model="department"
        placeholder="请输入"
        clearable
        @enter="search"
      />
          </label>
          <label class="query-field">
            <span class="query-field-label">所用问卷</span>
            <t-input
        v-model="questionnaire"
        placeholder="请输入"
        clearable
        @enter="search"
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
const { rows, loading, error, page, reload, goto } = useListPath('/admin/depart-eval-stat.jsonapi')

const semester = ref('')
const department = ref('')
const questionnaire = ref('')

const columns: DataGridColumn[] = [
  { colKey: 'departmentName', title: '开课院系' },
  { colKey: 'totalScore', title: '院系得分' },
]

const gridActions = [{ code: 'info', label: '查看详情', selection: 'one' as const }]

function search(): void {
  void reload({
    query: {
      'semester.id': semester.value || undefined,
      'departEvalStat.department.id': department.value || undefined,
      'departEvalStat.questionnaire.id': questionnaire.value || undefined,
    },
  })
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'info' && row) {
    router.push(`/admin/depart-eval-search/info?id=${row.id}`)
  }
}

onMounted(() => void reload())
</script>
