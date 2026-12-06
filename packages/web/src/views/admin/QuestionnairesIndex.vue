<template>
  <GridPage
    title="问卷列表"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    :actions="gridActions"
    @page-change="goto"
    @search="reload"
    @action="onAction"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">问卷描述</span>
            <t-input v-model="keyword" placeholder="请输入" clearable />
          </label>
          <div class="query-actions">
            <t-button variant="outline" type="submit">查询</t-button>
          </div>
        </template>
  </GridPage>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const keyword = ref('')
const { rows, loading, error, page, reload, goto } = useListPath('/admin/questionnaires.jsonapi')

const columns: DataGridColumn[] = [
  { colKey: 'id', title: '编号', width: 80 },
  { colKey: 'description', title: '问卷描述', minWidth: 220 },
  { colKey: 'title', title: '问卷表头', minWidth: 200 },
  { colKey: 'beginOn', title: '有效期', width: 200 },
]

const gridActions = [
  { code: 'add', label: '新增', theme: 'primary' as const },
  { code: 'edit', label: '修改' },
  { code: 'remove', label: '删除', theme: 'danger' as const, selection: 'one' as const },
]

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  if (action.code === 'add') {
    createNew()
  } else if (action.code === 'edit' && row) {
    router.push(`/questionnaire/questionnaire/form?id=${row.id}`)
  }
}

function createNew() {
  router.push('/questionnaire/questionnaire/form')
}

onMounted(() => void reload())
</script>
