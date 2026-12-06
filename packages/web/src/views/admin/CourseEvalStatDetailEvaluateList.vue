<template>
  <GridPage
    title="课程详细列表"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :actions="gridActions"
    :selectable="false"
    @action="onAction"
  >
    <template #actions>
      <t-button variant="outline" @click="router.back()">返回</t-button>
    </template>
    <template #default>
      <p class="notice">指标代码含义：A.完全同意 B.同意 C.一般 D.不同意 E.完全不同意。</p>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { MessagePlugin } from 'tdesign-vue-next'
import type { DataGridAction, DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { exportForm } from '@/utils/download'

const router = useRouter()
const route = useRoute()
const { rows, loading, error, reload } = useListPath(
  '/admin/course-eval-stat/detail-evaluate-list.jsonapi',
)
const exporting = ref(false)

// FTL 表头：选课号/教师/下发/有效/院系 + 动态 indicatorList 列（按页脚 A~E 指标语义展开）+ 总分
const columns: DataGridColumn[] = [
  { colKey: 'seqNo', title: '选课号' },
  { colKey: 'teacherName', title: '教师' },
  { colKey: 'release', title: '下发' },
  { colKey: 'valid', title: '有效' },
  { colKey: 'departName', title: '院系' },
  { colKey: 'indicatorA', title: 'A.完全同意' },
  { colKey: 'indicatorB', title: 'B.同意' },
  { colKey: 'indicatorC', title: 'C.一般' },
  { colKey: 'indicatorD', title: 'D.不同意' },
  { colKey: 'indicatorE', title: 'E.完全不同意' },
  { colKey: 'total', title: '总分' },
]

const gridActions: DataGridAction[] = [{ code: 'export', label: '导出' }]

async function exportData(): Promise<void> {
  if (exporting.value) return
  exporting.value = true
  try {
    await exportForm('/admin/course-eval-stat/detail-evaluate-list/export.jsonapi', {
      'semester.id': String(route.query['semester.id'] ?? '') || undefined,
      'department.id': String(route.query['department.id'] ?? '') || undefined,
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

onMounted(() => {
  void reload({
    query: {
      'semester.id': String(route.query['semester.id'] ?? '') || undefined,
      'department.id': String(route.query['department.id'] ?? '') || undefined,
    },
  })
})
</script>
