<template>
  <GridPage
    title="课程详细列表"
    :rows="questionRows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :actions="gridActions"
    :selectable="false"
    @action="onAction"
  >
    <template #summary>
      <t-descriptions :column="3" size="small" bordered>
        <t-descriptions-item label="选课号">{{ pick(detail, 'seqNo') }}</t-descriptions-item>
        <t-descriptions-item label="教师">{{ pick(detail, 'teacherName') }}</t-descriptions-item>
        <t-descriptions-item label="院系">{{ pick(detail, 'departName') }}</t-descriptions-item>
        <t-descriptions-item label="职称">{{ pick(detail, 'titleName') }}</t-descriptions-item>
        <t-descriptions-item label="总分">{{ pick(detail, 'disPlayAvgScore') }}</t-descriptions-item>
        <t-descriptions-item label="问卷">
          下发 {{ pick(detail, 'release') }} / 回收 {{ pick(detail, 'allTickets') }} / 有效
          {{ pick(detail, 'validTickets') }}
        </t-descriptions-item>
      </t-descriptions>
    </template>
    <template #actions>
      <t-button variant="outline" @click="router.back()">返回</t-button>
    </template>
    <template #default>
      <p class="notice">指标代码含义：A.完全同意 B.同意 C.一般 D.不同意 E.完全不同意。</p>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { MessagePlugin } from 'tdesign-vue-next'
import type { DataGridAction, DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { exportForm } from '@/utils/download'

const router = useRouter()
const route = useRoute()
const { rows, loading, error, reload } = useListPath(
  '/admin/evaluate-result-stat/detail-evaluate-result.jsonapi',
)
const exporting = ref(false)

const columns: DataGridColumn[] = [
  { colKey: 'contents', title: '问题内容' },
  { colKey: 'optionA', title: '选A' },
  { colKey: 'optionB', title: '选B' },
  { colKey: 'optionC', title: '选C' },
  { colKey: 'optionD', title: '选D' },
  { colKey: 'optionE', title: '选E' },
  { colKey: 'average', title: '均值' },
  { colKey: 'stddev', title: '标准差' },
]

const detail = computed(() => rows.value[0] ?? {})
const questionRows = computed(() =>
  rows.value.filter((row) => row.type === 'course-question-stats'),
)

function pick(source: unknown, ...keys: string[]): string {
  let current: unknown = source
  for (const key of keys) {
    if (current == null || typeof current !== 'object') return '-'
    current = (current as Record<string, unknown>)[key]
  }
  return current == null || current === '' ? '-' : String(current)
}

const gridActions: DataGridAction[] = [{ code: 'export', label: '导出' }]

async function exportData(): Promise<void> {
  if (exporting.value) return
  exporting.value = true
  try {
    await exportForm('/admin/evaluate-result-stat/detail-evaluate-result/export.jsonapi', {
      id: String(route.query.id ?? '') || undefined,
    }, '课程详细列表.xlsx')
  } catch (e) {
    MessagePlugin.error(e instanceof Error ? e.message : String(e))
  } finally {
    exporting.value = false
  }
}

function onAction(action: DataGridAction): void {
  if (action.code === 'export') void exportData()
}

onMounted(() => void reload({ query: { id: String(route.query.id ?? '') || undefined } }))
</script>
