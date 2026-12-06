<template>
  <section class="page">
    <section class="data-panel">
      <header class="data-header">
        <div class="data-title">
          <h2>问卷详细信息</h2>
        </div>
        <div class="data-header-tools">
          <t-button variant="outline" @click="goBack">返回</t-button>
        </div>
      </header>
      <main class="data-region report-body">
      <pre v-if="header.title" class="questionnaire-title">{{ header.title }}</pre>
      <t-descriptions :column="2" size="small" bordered>
        <t-descriptions-item label="问卷描述">{{ header.description || '—' }}</t-descriptions-item>
        <t-descriptions-item label="问卷制作部门">{{ header.depart || '—' }}</t-descriptions-item>
      </t-descriptions>

      <div v-if="error" class="empty-tip">{{ error }}</div>
      <div v-else-if="!loading && rows.length === 0" class="empty-tip">暂无数据</div>

      <table v-else class="info-table question-table">
        <thead>
          <tr>
            <th style="width: 15%">问题类型</th>
            <th style="width: 10%">问题分数</th>
            <th style="width: 50%">问题内容</th>
            <th style="width: 25%">选项</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(row, index) in rows" :key="String(row.id ?? index)">
            <td>{{ typeName(row) }}</td>
            <td>{{ text(row.score) }}</td>
            <td class="left">{{ index + 1 }}:{{ contentsOf(row) }}</td>
            <td>
              <label v-for="option in optionsOf(row)" :key="option" class="option-item">
                <input type="radio" disabled />
                {{ option }}
              </label>
            </td>
          </tr>
        </tbody>
      </table>
      </main>
    </section>
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/questionnaire/questionnaires/info.jsonapi'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const error = ref('')
const rows = ref<Row[]>([])
const header = reactive({ title: '', description: '', depart: '' })

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

function typeName(row: Row): string {
  return text(row.indicator?.name ?? row.questionType?.name ?? row.typeName)
}

function contentsOf(row: Row): string {
  return text(row.contents ?? row.content)
}

function optionsOf(row: Row): string[] {
  const group = row.optionGroup ?? row.options
  const list = Array.isArray(group) ? group : Array.isArray(group?.options) ? group.options : []
  return list
    .slice()
    .sort((a: any, b: any) => Number(b?.proportion ?? 0) - Number(a?.proportion ?? 0))
    .map((item: any) => text(item?.name))
    .filter(Boolean)
}

/** 与列表页一致：questionTree 按类别分组或扁平 questions 两种返回都兼容。 */
function extract(data: any): Row[] {
  if (!data) return []
  if (Array.isArray(data)) return data
  if (Array.isArray(data.questions)) return data.questions
  if (data.questionTree && typeof data.questionTree === 'object') {
    const list: Row[] = []
    for (const [key, value] of Object.entries<any>(data.questionTree)) {
      const typeNameValue = text((key as any)?.name ?? key)
      for (const item of Array.isArray(value) ? value : []) {
        list.push({ ...item, typeName: text(item.typeName ?? item.indicator?.name ?? typeNameValue) })
      }
    }
    return list
  }
  return []
}

onMounted(async () => {
  loading.value = true
  error.value = ''
  try {
    const doc = await apiClient.get(API, { query: { id: String(route.query.id ?? '') } })
    const data: any = Array.isArray(doc.data) ? (doc.data[0] ?? null) : doc.data
    header.title = text(data?.title)
    header.description = text(data?.description)
    header.depart = text(data?.depart?.name ?? data?.department?.name)
    rows.value = extract(data)
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
    rows.value = []
  } finally {
    loading.value = false
  }
})

function goBack(): void {
  void router.push('/questionnaire/questionnaire/list')
}
</script>

<style scoped>
.questionnaire-title {
  margin: 0 0 12px;
  text-align: center;
  font-weight: 600;
  white-space: pre-wrap;
}
.report-body {
  padding: 16px 18px;
}
.report-body .t-descriptions {
  margin-bottom: 12px;
}
.question-table th {
  background: var(--td-bg-color-container-hover, #f8fafc);
}
.question-table td.left {
  text-align: left;
}
.option-item {
  display: inline-flex;
  align-items: center;
  margin-right: 10px;
  font-weight: 400;
}
</style>
