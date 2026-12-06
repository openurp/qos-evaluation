<template>
  <section class="page admin-list-page">
    <section class="data-panel">
      <header class="data-header">
        <div class="data-title">
          <h2>{{ title }}</h2>
          <span class="data-count">{{ total }}</span>
        </div>
        <div class="data-header-tools">
          <slot name="actions" />
        </div>
      </header>

      <div v-if="$slots.summary" class="detail-summary">
        <slot name="summary" />
      </div>

      <div class="data-workbench" :class="{ 'data-workbench--query': $slots.search }">
        <aside v-if="$slots.search" class="query-panel">
          <div class="query-title">查询条件</div>
          <form class="query-fields" @submit.prevent="onSearch">
            <slot name="search" />
          </form>
        </aside>
        <main class="data-region">
          <div v-if="error" class="error">{{ error }}</div>
          <DataGrid
            :row-key="rowKey"
            :data="rows"
            :columns="columns"
            :loading="loading"
            :pagination="pagination"
            :actions="gridActions"
            :selectable="selectableRows"
            :column-configurable="columnConfigurable"
            toolbar-placement="auto"
            @page-change="onPageChange"
            @action="onAction"
          />
        </main>
      </div>
    </section>

    <slot />
  </section>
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
    selectable?: boolean
    columnConfigurable?: boolean
  }>(),
  {
    loading: false,
    error: '',
    rowKey: 'id',
    page: undefined,
    actions: () => [],
    selectable: undefined,
    columnConfigurable: true,
  },
)

const emit = defineEmits<{
  pageChange: [pageNumber: number]
  search: []
  action: [
    action: DataGridAction,
    row: Record<string, unknown> | undefined,
    selectedRows: Record<string, unknown>[],
  ]
}>()

const pagination = computed(() =>
  props.page
    ? { current: props.page.pageNumber, pageSize: props.page.pageSize, total: props.page.total }
    : undefined,
)

const total = computed(() => props.page?.total ?? props.rows.length)
const gridActions = computed(() => props.actions)
const selectableRows = computed(
  () => props.selectable ?? props.actions.some((action) => Boolean(action.selection)),
)

function onSearch(): void {
  emit('search')
}

function onPageChange(info: PageInfo): void {
  emit('pageChange', Number(info.current ?? 1))
}

function onAction(payload: { action: DataGridAction; selectedRows: Record<string, unknown>[] }): void {
  emit('action', payload.action, payload.selectedRows[0], payload.selectedRows)
}
</script>
