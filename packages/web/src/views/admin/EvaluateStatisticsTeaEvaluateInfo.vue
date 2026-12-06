<template>
  <section class="page admin-list-page">
    <section class="data-panel">
      <header class="data-header">
        <div class="data-title">
          <h2>评教统计</h2>
        </div>
        <div class="data-header-tools">
        <t-button variant="outline" @click="printPage">打印</t-button>
        <t-button variant="outline" @click="goBack">返回</t-button>
        </div>
      </header>

      <div class="detail-summary">
        <t-descriptions :column="2" size="small" bordered>
          <t-descriptions-item label="被评教师">{{ info.teacherName || '—' }}</t-descriptions-item>
          <t-descriptions-item label="所属院系">{{ info.departmentName || '—' }}</t-descriptions-item>
          <t-descriptions-item label="被评课程">{{ info.courseName || '—' }}</t-descriptions-item>
          <t-descriptions-item label="评价学期">{{ info.semesterName || '—' }}</t-descriptions-item>
          <t-descriptions-item label="该课程个人得分">{{ info.teacherScore ?? '—' }}</t-descriptions-item>
          <t-descriptions-item label="院系平均分">{{ info.departmentScore ?? '—' }}</t-descriptions-item>
          <t-descriptions-item label="全校平均分">{{ info.schoolScore ?? '—' }}</t-descriptions-item>
          <t-descriptions-item label="全校排名">
            {{ info.schoolRank || 0 }}/{{ info.schoolCount || 0 }}
          </t-descriptions-item>
          <t-descriptions-item label="院系排名">
            {{ info.departmentRank || 0 }}/{{ info.departmentCount || 0 }}
          </t-descriptions-item>
        </t-descriptions>
      </div>

      <main class="data-region">
        <div v-if="error" class="error">{{ error }}</div>
        <div v-else-if="!loading && rows.length === 0" class="empty-tip">暂无数据</div>
        <DataGrid v-else row-key="id" :data="rows" :columns="columns" :loading="loading" />
      </main>
    </section>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { DataGrid, type DataGridColumn } from '@beangle/bui-vue'
import { useListPath } from '@/composables/useList'
import { useStatFilters } from '@/composables/useStatFilters'

const router = useRouter()
const { textQuery } = useStatFilters()
const { rows, meta, loading, error, reload } = useListPath(
  '/admin/evaluate-statistics/tea-evaluate-info.jsonapi',
)

interface Info {
  teacherName?: string
  departmentName?: string
  courseName?: string
  semesterName?: string
  teacherScore?: number
  departmentScore?: number
  schoolScore?: number
  schoolRank?: number
  schoolCount?: number
  departmentRank?: number
  departmentCount?: number
}

const info = computed<Info>(() => (meta.value?.info ?? {}) as Info)

const columns: DataGridColumn[] = [
  { colKey: 'indicatorName', title: '问题信息' },
  { colKey: 'score', title: '个人各项得分均值' },
  { colKey: 'departmentScore', title: '院系各项得分均值' },
  { colKey: 'averageScore', title: '全校各项得分均值' },
]

function goBack(): void {
  void router.back()
}

function printPage(): void {
  window.print()
}

onMounted(() => void reload({ query: { id: textQuery('id') } }))
</script>
