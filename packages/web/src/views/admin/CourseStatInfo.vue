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
        <t-descriptions-item label="参评人数">{{ pick(detail, 'tickets') }}</t-descriptions-item>
        <t-descriptions-item label="总分">{{ pick(detail, 'score') }}</t-descriptions-item>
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
// data[0] 是概要，其后为问题明细行
const { rows, loading, error, reload } = useListPath('/admin/course-stat/info.jsonapi', {
  id: String(route.query.id ?? ''),
})

const columns: DataGridColumn[] = [
  { colKey: 'seq', title: '序号' },
  { colKey: 'indicatorName', title: '问题分类' },
  { colKey: 'contents', title: '问题内容' },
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
