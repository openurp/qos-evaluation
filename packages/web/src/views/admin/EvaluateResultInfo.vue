<template>
  <GridPage
    title="课程问卷详细结果"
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
    <div style="margin-top: 16px">
      <strong>备注：</strong>
      <p style="padding: 0 10px">{{ remark }}</p>
    </div>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const route = useRoute()
const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/evaluate-result/info.jsonapi',
  { id: String(route.query.id ?? '') },
)

const columns: DataGridColumn[] = [
  { colKey: 'indicatorName', title: '问题类型' },
  { colKey: 'questionContents', title: '问题内容' },
  { colKey: 'optionName', title: '所选项' },
  { colKey: 'score', title: '所得分' },
]

const remark = computed(() => {
  const value = rows.value[0]?.['remark']
  return value == null || value === '' ? '-' : String(value)
})

onMounted(() => void reload())
</script>
