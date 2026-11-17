<template>
  <GridPage
    title="历史课程评教汇总"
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
    <template #default>
      <div class="legacy-title" style="margin-top: 8px">课程质量评价全校汇总历史对比</div>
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
  '/admin/course-eval-stat/history-college-stat.jsonapi',
)

// 评价档次列（好/较好/中/较差/差）取自 FTL 中评估标准名称；区间随 assessCriteria 动态，此处省略
const columns: DataGridColumn[] = [
  { colKey: 'semester', title: '学年学期' },
  { colKey: 'total', title: '总数' },
  { colKey: 'good', title: '好' },
  { colKey: 'better', title: '较好' },
  { colKey: 'medium', title: '中' },
  { colKey: 'poor', title: '较差' },
  { colKey: 'worst', title: '差' },
]

onMounted(() => void reload())
</script>
