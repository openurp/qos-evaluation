<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">院系导师统计详细信息</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="router.back()">返回</t-button>
      </div>
    </div>

    <div class="grid-card">
      <div v-if="error" class="empty-tip">{{ error }}</div>
      <div v-else-if="!loading && rows.length === 0" class="empty-tip">暂无数据</div>
      <table v-else class="gridtable">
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
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const { rows, loading, error, reload } = useListPath('/admin/evaluate-result-stat/info.jsonapi')

interface Column {
  key: string
  title: string
}

// FTL 主体为空页（仅工具栏），表格结构按统计明细通用列兜底
const columns: Column[] = [
  { key: 'semesterName', title: '学期' },
  { key: 'clazzCrn', title: '选课号' },
  { key: 'courseName', title: '课程名称' },
  { key: 'teacherName', title: '教师姓名' },
  { key: 'departName', title: '院系名称' },
  { key: 'totalScore', title: '总分' },
]

function text(value: unknown): string {
  return value == null ? '' : String(value)
}

onMounted(() => void reload())
</script>
