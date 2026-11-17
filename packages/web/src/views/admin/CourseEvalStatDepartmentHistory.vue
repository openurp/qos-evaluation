<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">课程质量评价学院汇总历史对比</h2>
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
  '/admin/course-eval-stat/department-history.jsonapi',
)

interface Column {
  key: string
  title: string
}

// FTL 双层表头拍平：平均分/人次/比例 各分「学院」「学校」两列；档次列随 grades 动态，取固定五档
const grades = ['好', '较好', '中', '较差', '差']
const columns: Column[] = [
  { key: 'time', title: '评价时间' },
  { key: 'avgDepart', title: '平均分-学院' },
  { key: 'avgCollege', title: '平均分-学校' },
  ...grades.flatMap((g) => [
    { key: `${g}CountDepart`, title: `${g}（人次）-学院` },
    { key: `${g}CountCollege`, title: `${g}（人次）-学校` },
    { key: `${g}RatioDepart`, title: `所占比例（%）-学院-${g}` },
    { key: `${g}RatioCollege`, title: `所占比例（%）-学校-${g}` },
  ]),
]

function text(value: unknown): string {
  return value == null ? '' : String(value)
}

onMounted(() => void reload())
</script>
