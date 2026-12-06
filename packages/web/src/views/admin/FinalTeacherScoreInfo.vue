<template>
  <GridPage
    title="教师评教统计详细信息"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  >
    <template #summary>
      <t-descriptions :column="3" size="small" bordered>
        <t-descriptions-item label="教师姓名">{{ value(detail.teacherName) }}</t-descriptions-item>
        <t-descriptions-item label="职称">{{ value(detail.titleName) }}</t-descriptions-item>
        <t-descriptions-item label="总分">{{ value(detail.score) }}</t-descriptions-item>
        <t-descriptions-item label="问卷下发数量">{{ value(detail.numbers) }}</t-descriptions-item>
        <t-descriptions-item label="问卷回收数量">{{ value(detail.number2) }}</t-descriptions-item>
        <t-descriptions-item label="问卷有效数量">{{ value(detail.number1) }}</t-descriptions-item>
      </t-descriptions>
    </template>
    <template #actions>
      <t-button variant="outline" @click="goBack">返回</t-button>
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
const { rows, meta, loading, error, page, reload, goto } = useListPath(
  '/admin/final-teacher-score/info.jsonapi',
  { id: String(route.query.id ?? '') },
)

const detail = computed(() => ((meta.value as any)?.detail ?? {}) as Record<string, unknown>)

function value(input: unknown): string {
  return input === undefined || input === null || input === '' ? '-' : String(input)
}

const columns: DataGridColumn[] = [
  { colKey: 'questionContent', title: '问题内容' },
  { colKey: 'optionName', title: '选项' },
  { colKey: 'averageScore', title: '平均得分' },
]

function goBack(): void {
  void router.back()
}

onMounted(() => void reload())
</script>
