<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">院系课程评教详情</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="router.back()">返回</t-button>
      </div>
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
        每个学院两行：第一行「学院（平均分）」，第二行「人数」与各选项占比。
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const { rows, loading, error, reload } = useListPath(
  '/admin/course-eval-stat/department-stat-report.jsonapi',
)

interface Column {
  key: string
  title: string
}

// 选项列来自 FTL 动态 options（按名称排序），列名取问卷选项默认语义
const columns: Column[] = [
  { key: 'departmentName', title: '学院（平均分）' },
  { key: 'stdCount', title: '人数' },
  { key: 'optionA', title: '完全同意' },
  { key: 'optionB', title: '同意' },
  { key: 'optionC', title: '一般' },
  { key: 'optionD', title: '不同意' },
  { key: 'optionE', title: '完全不同意' },
]

function text(value: unknown): string {
  return value == null ? '' : String(value)
}

onMounted(() => void reload())
</script>
