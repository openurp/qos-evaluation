<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">课程详细列表</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="router.back()">返回</t-button>
      </div>
    </div>

    <div style="margin-bottom: 16px; border: 1px solid #006cb2">
      <table class="legacy-info-table">
        <tbody>
          <tr>
            <td class="title" style="text-align: center">选课号</td>
            <td style="padding-left: 10px">{{ pick(detail, 'seqNo') }}</td>
            <td class="title" style="text-align: center">教师</td>
            <td style="padding-left: 10px">{{ pick(detail, 'teacherName') }}</td>
            <td class="title" style="text-align: center">院系</td>
            <td style="padding-left: 10px">{{ pick(detail, 'departName') }}</td>
          </tr>
          <tr>
            <td class="title" style="text-align: center">职称</td>
            <td style="padding-left: 10px">{{ pick(detail, 'titleName') }}</td>
            <td class="title" style="text-align: center">总分</td>
            <td style="padding-left: 10px">{{ pick(detail, 'disPlayAvgScore') }}</td>
            <td class="title" style="text-align: center">问卷</td>
            <td style="padding-left: 10px">
              下发:{{ pick(detail, 'release') }}/回收:{{ pick(detail, 'allTickets') }}/有效:{{
                pick(detail, 'validTickets')
              }}
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div class="grid-card">
      <table class="gridtable">
        <thead>
          <tr>
            <th v-for="c in columns" :key="c.key">{{ c.title }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(row, i) in rows" :key="i">
            <td v-for="c in columns" :key="c.key">{{ text(row[c.key]) }}</td>
          </tr>
        </tbody>
      </table>
      <div v-if="error" class="empty-tip">{{ error }}</div>
      <div v-else-if="!loading && rows.length === 0" class="empty-tip">暂无数据</div>
      <div class="empty-tip" style="text-align: left">
        指标代码含义：A.完全同意 B.同意 C. 一般 D.不同意 E.完全不同意
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const { rows, loading, error, reload } = useListPath(
  '/admin/evaluate-result-stat/detail-evaluate-result.jsonapi',
)

interface Column {
  key: string
  title: string
}

const columns: Column[] = [
  { key: 'contents', title: '问题内容' },
  { key: 'optionA', title: '选A' },
  { key: 'optionB', title: '选B' },
  { key: 'optionC', title: '选C' },
  { key: 'optionD', title: '选D' },
  { key: 'optionE', title: '选E' },
  { key: 'average', title: '均值' },
  { key: 'stddev', title: '标准差' },
]

const detail = computed(() => rows.value[0] ?? {})

function pick(source: unknown, ...keys: string[]): string {
  let current: unknown = source
  for (const key of keys) {
    if (current == null || typeof current !== 'object') return '-'
    current = (current as Record<string, unknown>)[key]
  }
  return current == null || current === '' ? '-' : String(current)
}

function text(value: unknown): string {
  return value == null ? '' : String(value)
}

onMounted(() => void reload())
</script>
