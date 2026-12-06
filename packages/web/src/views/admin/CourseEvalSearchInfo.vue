<template>
  <GridPage
    title="课程评教统计详细信息"
    :rows="questionRows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :selectable="false"
  >
    <template #summary>
      <t-descriptions :column="3" size="small" bordered>
        <t-descriptions-item label="课程序号">{{ pick(detail, 'crn') }}</t-descriptions-item>
        <t-descriptions-item label="课程名称">{{ pick(detail, 'course', 'name') }}</t-descriptions-item>
        <t-descriptions-item label="开课院系">{{ pick(detail, 'teachDepart', 'name') }}</t-descriptions-item>
        <t-descriptions-item label="教师姓名">{{ pick(detail, 'teacher', 'name') }}</t-descriptions-item>
        <t-descriptions-item label="问卷有效数量">{{ pick(detail, 'tickets') }}</t-descriptions-item>
        <t-descriptions-item label="平均分">{{ pick(detail, 'score') }}</t-descriptions-item>
      </t-descriptions>
    </template>
    <template #actions>
      <t-button variant="outline" @click="router.back()">返回</t-button>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const route = useRoute()
// data[0] 是概要（概要区），其后才是问题明细行
const { rows, loading, error, reload } = useListPath('/admin/course-eval-search/info.jsonapi', {
  id: String(route.query.id ?? ''),
})

// 选项列（完全同意~完全不同意）来自 FTL 动态 options，列名取问卷选项默认语义
const columns: DataGridColumn[] = [
  { colKey: 'contents', title: '问题内容' },
  { colKey: 'optionA', title: '完全同意' },
  { colKey: 'optionB', title: '同意' },
  { colKey: 'optionC', title: '一般' },
  { colKey: 'optionD', title: '不同意' },
  { colKey: 'optionE', title: '完全不同意' },
  { colKey: 'score', title: '平均得分' },
]

const detail = computed(() => rows.value[0] ?? {})
const questionRows = computed(() => rows.value.slice(1))

function pick(source: unknown, ...keys: string[]): string {
  let current: unknown = source
  for (const key of keys) {
    if (current == null || typeof current !== 'object') return '-'
    current = (current as Record<string, unknown>)[key]
  }
  return current == null || current === '' ? '-' : String(current)
}

onMounted(() => void reload())
</script>
