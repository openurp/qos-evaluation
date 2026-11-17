<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">本次课程质量评价学院统计汇总表</h2>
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
        每个学院两行：第一行「学院（平均分）」，第二行「人数」与「学院比例（%）」。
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
  '/admin/course-eval-stat/depertment-course-stat.jsonapi',
)

interface Column {
  key: string
  title: string
}

// FTL 表头：学院（平均分） | (空) | 各评价档次；档次区间随 assessCriteria 动态，此处省略
const columns: Column[] = [
  { key: 'departmentName', title: '学院（平均分）' },
  { key: 'rowType', title: '' },
  { key: 'good', title: '好' },
  { key: 'better', title: '较好' },
  { key: 'medium', title: '中' },
  { key: 'poor', title: '较差' },
  { key: 'worst', title: '差' },
]

function text(value: unknown): string {
  return value == null ? '' : String(value)
}

onMounted(() => void reload())
</script>
