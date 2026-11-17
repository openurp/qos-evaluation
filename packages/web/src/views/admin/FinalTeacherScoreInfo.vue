<template>
  <GridPage
    title="教师评教统计详细信息"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  >
    <template #actions>
      <t-button variant="outline" @click="goBack">返回</t-button>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const route = useRoute()
const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/final-teacher-score/info.jsonapi',
  { id: String(route.query.id ?? '') },
)

const columns: DataGridColumn[] = [
  { colKey: 'questionContent', title: '问题内容' },
  { colKey: 'optionName', title: '选项' },
  { colKey: 'averageScore', title: '平均得分' },
]

function goBack(): void {
  void router.back()
}

onMounted(() => void reload())
</script>
