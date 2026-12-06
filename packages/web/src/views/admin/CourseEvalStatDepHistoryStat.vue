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
    @search="search"
    @action="onAction"
  >
    <template #actions>
      <t-button variant="outline" @click="router.back()">返回</t-button>
    </template>
    <template #search>
          <label class="query-field">
            <span class="query-field-label">院系</span>
            <t-select v-model="department" :options="departOptions" placeholder="请选择" clearable />
          </label>
          <div class="query-actions">
            <t-button variant="outline" type="submit">查询</t-button>
          </div>
        </template>
    <template #default>
      <div class="legacy-title" style="margin-top: 8px">课程质量评价汇总历史对比</div>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useRoute } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { useMetaColumns } from '@/composables/useScoreColumns'
import { apiClient } from '@/api/client'

const router = useRouter()
const route = useRoute()
const { rows, meta, loading, error, page, reload, goto } = useListPath(
  '/admin/course-eval-stat/dep-history-stat.jsonapi',
)

const department = ref(String(route.query['department.id'] ?? '20'))
const departOptions = ref<{ label: string; value: string }[]>([])

const gradeColumns = useMetaColumns(meta, 'grades')
const columns = computed<DataGridColumn[]>(() => [
  { colKey: 'semester', title: '学年学期' },
  { colKey: 'total', title: '总数' },
  ...gradeColumns.value,
])

const gridActions = [{ code: 'detail', label: '比较明细', selection: 'one' as const }]

function search(): void {
  void reload({
    query: {
      'semester.id': String(route.query['semester.id'] ?? '') || undefined,
      'department.id': department.value || undefined,
    },
  })
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'detail' && row) {
    const semesterId = String(row.id ?? '').replace(/^sem-/, '')
    const departId = department.value.trim()
    const query = new URLSearchParams()
    if (semesterId) query.set('semester.id', semesterId)
    if (departId) query.set('department.id', departId)
    router.push(`/admin/course-eval-stat/department-history-detail?${query.toString()}`)
  }
}

onMounted(async () => {
  try {
    const doc = await apiClient.get('/admin/evaluate-statistics/options.jsonapi')
    const data: any = Array.isArray(doc.data) ? undefined : doc.data
    departOptions.value = (data?.departments ?? []).map((item: any) => ({
      label: String(item.name ?? item.id),
      value: String(item.id),
    }))
  } catch {
    departOptions.value = []
  }
  search()
})
</script>
