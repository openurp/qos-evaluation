<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">评教统计</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="goBack">返回</t-button>
      </div>
    </div>

    <div class="grid-card">
      <t-descriptions :column="2" bordered>
        <t-descriptions-item label="被评教师">{{ info.teacherName || '—' }}</t-descriptions-item>
        <t-descriptions-item label="所属院系">{{ info.departmentName || '—' }}</t-descriptions-item>
      </t-descriptions>
      <div v-if="error" class="empty-tip">{{ error }}</div>
      <div v-else-if="!loading && rows.length === 0" class="empty-tip">暂无数据</div>
      <DataGrid
        v-else
        row-key="id"
        :data="rows"
        :columns="columns"
        :loading="loading"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { DataGrid, type DataGridColumn } from '@beangle/bui-vue'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const { rows, loading, error, reload } = useListPath(
  '/admin/evaluate-statistics/tea-evaluate-info.jsonapi',
)

const info = reactive({ teacherName: '', departmentName: '' })

const columns: DataGridColumn[] = [
  { colKey: 'indicatorName', title: '评价指标' },
  { colKey: 'score', title: '得分' },
  { colKey: 'averageScore', title: '平均得分' },
]

function goBack(): void {
  void router.back()
}

onMounted(() => void reload())
</script>
