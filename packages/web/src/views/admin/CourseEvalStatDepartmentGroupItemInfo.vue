<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">本次课程质量评价学院分项统计汇总表</h2>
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
        行结构：每个指标分「人次 / 学院比例（%）/ 学校比例（%）」三行（FTL rowspan=3）。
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
  '/admin/course-eval-stat/department-group-item-info.jsonapi',
)

interface Column {
  key: string
  title: string
}

// FTL 表头：项目 | (空) | 好 | 较好 | 中 | 较差 | 差（档次列固定文本）
const columns: Column[] = [
  { key: 'item', title: '项目' },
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
