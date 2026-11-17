<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">教师历史评教信息</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="router.back()">返回</t-button>
      </div>
    </div>

    <div style="margin-bottom: 30px; border: 1px solid #006cb2">
      <table class="legacy-info-table">
        <tbody>
          <tr>
            <td class="title" style="text-align: center">教师姓名</td>
            <td style="padding-left: 10px">{{ pick(detail, 'name') }}</td>
            <td class="title" style="text-align: center">职称</td>
            <td style="padding-left: 10px">{{ pick(detail, 'title', 'name') }}</td>
            <td class="title" style="text-align: center">院系</td>
            <td style="padding-left: 10px">{{ pick(detail, 'department', 'name') }}</td>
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
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const { rows, loading, error, reload } = useListPath(
  '/admin/course-eval-stat/evaluate-teach-history.jsonapi',
)

interface Column {
  key: string
  title: string
}

const columns: Column[] = [
  { key: 'semester', title: '学年学期' },
  { key: 'crn', title: '课程序号' },
  { key: 'courseName', title: '课程名称' },
  { key: 'courseTypeName', title: '课程类别' },
  { key: 'score', title: '得分' },
  { key: 'validTickets', title: '有效票数' },
  { key: 'departRank', title: '院系排名' },
  { key: 'schoolRank', title: '全校排名' },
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
