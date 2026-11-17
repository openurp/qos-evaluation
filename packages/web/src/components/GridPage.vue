<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">{{ title }}</h2>
      <div class="page-toolbar-actions">
        <slot name="actions" />
      </div>
    </div>

    <!--
      列表工作台：bui-vue 官方约定（styles/workbench.css + styles/query-form.css）。
      有搜索槽 → 左 query-panel（label:input 字段）+ 右数据区；无搜索槽 → 单列数据区。
    -->
    <section class="page-panel page-panel--workbench">
      <div class="data-workbench" :class="{ 'data-workbench--query': $slots.search }">
        <aside v-if="$slots.search" class="query-panel">
          <div class="query-title">查询条件</div>
          <div class="query-fields">
            <slot name="search" />
          </div>
        </aside>
        <main class="data-region">
          <DataGrid
            :row-key="rowKey"
            :data="rows"
            :columns="columns"
            :loading="loading"
            :pagination="pagination"
            :actions="gridActions"
            @page-change="onPageChange"
            @action="onAction"
          />
          <!-- DataGrid 自带空态与分页，这里只补充错误信息 -->
          <div v-if="error" class="empty-tip">{{ error }}</div>
        </main>
      </div>
    </section>

    <slot />
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { DataGrid, type DataGridAction, type DataGridColumn } from '@beangle/bui-vue'
import type { PageInfo } from 'tdesign-vue-next'

const props = withDefaults(
  defineProps<{
    title: string
    rows: Record<string, unknown>[]
    columns: DataGridColumn[]
    loading?: boolean
    error?: string
    rowKey?: string
    page?: { pageNumber: number; pageSize: number; total: number }
    actions?: DataGridAction[]
  }>(),
  { loading: false, error: '', rowKey: 'id', page: undefined, actions: () => [] },
)

const emit = defineEmits<{
  pageChange: [pageNumber: number]
  action: [action: DataGridAction, row: Record<string, unknown> | undefined]
}>()

const pagination = computed(() =>
  props.page
    ? { current: props.page.pageNumber, pageSize: props.page.pageSize, total: props.page.total }
    : undefined,
)

const gridActions = computed(() => props.actions)

function onPageChange(info: PageInfo): void {
  emit('pageChange', Number(info.current ?? 1))
}

function onAction(payload: { action: DataGridAction; selectedRows: Record<string, unknown>[] }): void {
  emit('action', payload.action, payload.selectedRows[0])
}
</script>
