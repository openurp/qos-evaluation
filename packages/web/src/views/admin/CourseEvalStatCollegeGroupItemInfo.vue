<template>
  <GridPage
    title="本次课程质量评价全校分项统计汇总表"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  >
    <template #actions>
      <t-button variant="outline" @click="router.back()">返回</t-button>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/course-eval-stat/college-group-item-info.jsonapi',
)

// 评价档次列（好/较好/中/较差/差）取自 FTL 中评估标准名称；区间随 assessCriteria 动态，此处省略
const columns: DataGridColumn[] = [
  { colKey: 'indicatorName', title: '问题类别' },
  { colKey: 'total', title: '总数' },
  { colKey: 'good', title: '好' },
  { colKey: 'better', title: '较好' },
  { colKey: 'medium', title: '中' },
  { colKey: 'poor', title: '较差' },
  { colKey: 'worst', title: '差' },
]

onMounted(() => void reload())
</script>
