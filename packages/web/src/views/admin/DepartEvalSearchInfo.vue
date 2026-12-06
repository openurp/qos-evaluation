<template>
  <GridPage
    title="课程评教统计详细信息"
    :rows="gridRows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :selectable="false"
  >
    <template #summary>
      <t-descriptions :column="3" size="small" bordered>
        <t-descriptions-item label="开课院系">{{ detail.department?.name || '-' }}</t-descriptions-item>
        <t-descriptions-item label="总分">{{ value(detail.totalScore) }}</t-descriptions-item>
        <t-descriptions-item label="问卷下发数量">{{ value(detail.numbers) }}</t-descriptions-item>
        <t-descriptions-item label="问卷回收数量">{{ value(detail.number2) }}</t-descriptions-item>
        <t-descriptions-item label="问卷有效数量">{{ value(detail.number1) }}</t-descriptions-item>
      </t-descriptions>
    </template>
    <template #actions>
      <t-button variant="outline" @click="router.back()">返回</t-button>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { unwrapResource, type JsonApiResource } from '@beangle/ems-app'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { apiClient } from '@/api/client'

interface QuestionOption {
  name: string
  proportion: number
  count: number
}

interface QuestionRow {
  id: string
  contents: string
  priority: number
  score: number
  options: QuestionOption[]
}

interface Detail {
  department?: { id?: string; name?: string }
  semester?: string
  totalScore?: number
  numbers?: number
  number2?: number
  number1?: number
}

const API = '/admin/depart-eval-search/info.jsonapi'
const route = useRoute()
const router = useRouter()

const loading = ref(false)
const error = ref('')
const detail = ref<Detail>({})
const questions = ref<QuestionRow[]>([])

const optionNames = computed(() => {
  const proportions = new Map<string, number>()
  for (const row of questions.value) {
    for (const option of row.options) {
      const prev = proportions.get(option.name) ?? -1
      if (option.proportion > prev) proportions.set(option.name, option.proportion)
    }
  }
  return [...proportions.entries()].sort((a, b) => b[1] - a[1]).map(([name]) => name)
})

function optionKey(name: string): string {
  return `option:${name}`
}

const columns = computed<DataGridColumn[]>(() => [
  { colKey: 'contents', title: '问题内容' },
  ...optionNames.value.map((name) => ({ colKey: optionKey(name), title: name })),
  { colKey: 'scoreText', title: '平均得分' },
])

const gridRows = computed(() =>
  questions.value.map((row) => {
    const values: Record<string, unknown> = {
      id: row.id,
      contents: row.contents,
      scoreText: value(row.score),
    }
    for (const name of optionNames.value) values[optionKey(name)] = optionCount(row, name)
    return values
  }),
)

function text(value: unknown): string {
  return value === undefined || value === null || value === '' ? '-' : String(value)
}

const value = text

function optionCount(row: QuestionRow, name: string): number {
  return row.options.find((o) => o.name === name)?.count ?? 0
}

async function load(): Promise<void> {
  const id = String(route.query.id ?? '')
  if (!id) {
    questions.value = []
    return
  }
  loading.value = true
  error.value = ''
  try {
    const doc = await apiClient.get<JsonApiResource[]>(API, { query: { id } })
    detail.value = ((doc as any).meta?.detail ?? {}) as Detail
    questions.value = (doc.data ?? []).map((resource) => {
      const row = unwrapResource(resource) as Record<string, any>
      return {
        id: String(resource.id ?? row.id ?? ''),
        contents: String(row.contents ?? ''),
        priority: Number(row.priority ?? 0),
        score: Number(row.score ?? 0),
        options: Array.isArray(row.options)
          ? row.options.map((o: any) => ({
              name: String(o?.name ?? ''),
              proportion: Number(o?.proportion ?? 0),
              count: Number(o?.count ?? 0),
            }))
          : [],
      }
    })
    questions.value.sort((a, b) => a.priority - b.priority)
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
    questions.value = []
  } finally {
    loading.value = false
  }
}

onMounted(() => void load())
</script>
