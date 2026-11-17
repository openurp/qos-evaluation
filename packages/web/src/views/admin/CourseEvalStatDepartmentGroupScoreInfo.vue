<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">课程分项得分统计</h2>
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
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const { rows, loading, error, reload } = useListPath(
  '/admin/course-eval-stat/department-group-score-info.jsonapi',
)

interface Column {
  key: string
  title: string
}

// 指标列（指标一~四）对应 FTL 动态 indicatorList（数据行按 A/B/C/D 取值），此处取固定占位
const columns: Column[] = [
  { key: 'seqNo', title: '课程序号' },
  { key: 'departmentName', title: '院系' },
  { key: 'courseName', title: '课程名称' },
  { key: 'courseCode', title: '课程代码' },
  { key: 'teacherName', title: '教师名称' },
  { key: 'stdCount', title: '应选人数' },
  { key: 'validTickets', title: '实选人数' },
  { key: 'indicatorA', title: '指标一' },
  { key: 'indicatorB', title: '指标二' },
  { key: 'indicatorC', title: '指标三' },
  { key: 'indicatorD', title: '指标四' },
  { key: 'total', title: '总评' },
]

function text(value: unknown): string {
  return value == null ? '' : String(value)
}

onMounted(() => void reload())
</script>
