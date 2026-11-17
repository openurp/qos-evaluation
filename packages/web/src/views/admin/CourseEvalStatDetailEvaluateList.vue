<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">课程详细列表</h2>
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
        指标代码含义：A.完全同意 B.同意 C. 一般 D.不同意 E.完全不同意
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
  '/admin/course-eval-stat/detail-evaluate-list.jsonapi',
)

interface Column {
  key: string
  title: string
}

// FTL 表头：选课号/教师/下发/有效/院系 + 动态 indicatorList 列（按页脚 A~E 指标语义展开）+ 总分
const columns: Column[] = [
  { key: 'seqNo', title: '选课号' },
  { key: 'teacherName', title: '教师' },
  { key: 'release', title: '下发' },
  { key: 'valid', title: '有效' },
  { key: 'departName', title: '院系' },
  { key: 'indicatorA', title: 'A.完全同意' },
  { key: 'indicatorB', title: 'B.同意' },
  { key: 'indicatorC', title: 'C.一般' },
  { key: 'indicatorD', title: 'D.不同意' },
  { key: 'indicatorE', title: 'E.完全不同意' },
  { key: 'total', title: '总分' },
]

function text(value: unknown): string {
  return value == null ? '' : String(value)
}

onMounted(() => void reload())
</script>
