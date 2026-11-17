<template>
  <GridPage
    title="历史课程评教汇总"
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
      <t-button variant="outline" @click="router.back()">返回</t-button>
    </template>
    <template #search>
          <label class="query-field">
            <span class="query-field-label">院系</span>
            <t-input v-model="department" placeholder="请输入" clearable @enter="search" />
          </label>
          <div class="query-actions">
            <t-button variant="outline" @click="search">查询</t-button>
          </div>
        </template>
    <template #default>
      <div class="legacy-title" style="margin-top: 8px">课程质量评价汇总历史对比</div>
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
  '/admin/course-eval-stat/dep-history-stat.jsonapi',
)

const department = ref('')

// 评价档次列（好/较好/中/较差/差）取自 FTL 中评估标准名称；区间随 assessCriteria 动态，此处省略
const columns: DataGridColumn[] = [
  { colKey: 'semester', title: '学年学期' },
  { colKey: 'total', title: '总数' },
  { colKey: 'good', title: '好' },
  { colKey: 'better', title: '较好' },
  { colKey: 'medium', title: '中' },
  { colKey: 'poor', title: '较差' },
  { colKey: 'worst', title: '差' },
]

const gridActions = [{ code: 'detail', label: '比较明细', selection: 'one' as const }]

function search(): void {
  void reload({ query: { 'department.id': department.value || undefined } })
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'detail' && row) {
    router.push(`/admin/course-eval-stat/department-history-detail?id=${row.id}`)
  }
}

onMounted(() => void reload())
</script>
