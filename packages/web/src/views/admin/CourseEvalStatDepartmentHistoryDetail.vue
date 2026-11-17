<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">本次课程质量评价学院汇总表</h2>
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
        表尾另有「学院平均分」「学校平均分」汇总行（FTL 固定两行）。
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
  '/admin/course-eval-stat/department-history-detail.jsonapi',
)

interface Column {
  key: string
  title: string
}

// 「各项得分」列数随问卷题目数（maxTDSize）动态，此处取 1~5 占位；其余列名与顺序取自 FTL 表头
const columns: Column[] = [
  { key: 'departRank', title: '学院排名' },
  { key: 'schoolRank', title: '全校排名' },
  { key: 'teacherName', title: '教师名称' },
  { key: 'courseName', title: '课程名称' },
  { key: 'validTickets', title: '评教人数' },
  { key: 'score1', title: '1' },
  { key: 'score2', title: '2' },
  { key: 'score3', title: '3' },
  { key: 'score4', title: '4' },
  { key: 'score5', title: '5' },
  { key: 'total', title: '总分' },
]

function text(value: unknown): string {
  return value == null ? '' : String(value)
}

onMounted(() => void reload())
</script>
