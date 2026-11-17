<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">课程评教统计详细信息</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="router.back()">返回</t-button>
      </div>
    </div>

    <div style="margin-bottom: 30px; border: 1px solid #006cb2">
      <table class="legacy-info-table">
        <tbody>
          <tr>
            <td class="title" style="text-align: center">课程序号</td>
            <td style="padding-left: 10px">{{ pick(detail, 'crn') }}</td>
            <td class="title" style="text-align: center">课程名称</td>
            <td style="padding-left: 10px">{{ pick(detail, 'course', 'name') }}</td>
            <td class="title" style="text-align: center">开课院系</td>
            <td style="padding-left: 10px">{{ pick(detail, 'teachDepart', 'name') }}</td>
          </tr>
          <tr>
            <td class="title" style="text-align: center">教师姓名</td>
            <td style="padding-left: 10px">{{ pick(detail, 'teacher', 'name') }}</td>
            <td class="title" style="text-align: center">问卷有效数量</td>
            <td style="padding-left: 10px">{{ pick(detail, 'tickets') }}</td>
            <td class="title" style="text-align: center">平均分</td>
            <td style="padding-left: 10px">{{ pick(detail, 'score') }}</td>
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
          <tr v-for="(row, i) in questionRows" :key="i">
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
import { useRoute, useRouter } from 'vue-router'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const route = useRoute()
// data[0] 是概要（概要区），其后才是问题明细行
const { rows, loading, error, reload } = useListPath('/admin/course-eval-search/info.jsonapi', {
  id: String(route.query.id ?? ''),
})

interface Column {
  key: string
  title: string
}

// 选项列（完全同意~完全不同意）来自 FTL 动态 options，列名取问卷选项默认语义
const columns: Column[] = [
  { key: 'contents', title: '问题内容' },
  { key: 'optionA', title: '完全同意' },
  { key: 'optionB', title: '同意' },
  { key: 'optionC', title: '一般' },
  { key: 'optionD', title: '不同意' },
  { key: 'optionE', title: '完全不同意' },
  { key: 'score', title: '平均得分' },
]

const detail = computed(() => rows.value[0] ?? {})
const questionRows = computed(() => rows.value.slice(1))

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
