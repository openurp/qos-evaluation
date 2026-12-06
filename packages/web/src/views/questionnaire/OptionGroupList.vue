<template>
  <GridPage
    title="选项组"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    :actions="gridActions"
    @page-change="goto"
    @action="onAction"
  />
</template>

<script setup lang="ts">
import { h, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useListPath } from '@/composables/useList'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/questionnaire/option-group/list.jsonapi'
const REMOVE_API = '/questionnaire/option-group.jsonapi'
const router = useRouter()
const { rows, loading, error, page, reload, goto } = useListPath(API)

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

type CellFn = NonNullable<DataGridColumn['cell']>
/** tdesign 运行时以 (h, params) 调用 column.cell，类型声明只有 params，这里做一次收窄。 */
const cell = (fn: (render: typeof h, params: { row: Row }) => unknown): CellFn => fn as unknown as CellFn

const selectionColumn: DataGridColumn = {
  colKey: 'row-select',
  type: 'multiple',
  width: 40,
  minWidth: 40,
  fixed: 'left',
  align: 'center',
}

const columns: DataGridColumn[] = [
  selectionColumn,
  {
    colKey: 'name',
    title: '名称',
    minWidth: 220,
    cell: cell((_h, { row }) => text((row as Row).name)),
  },
  {
    colKey: 'options',
    title: '选项',
    minWidth: 320,
    cell: cell((_h, { row }) => {
      const options = (row as Row).options
      if (!Array.isArray(options) || options.length === 0) return '无内容'
      return options
        .slice()
        .sort((a: any, b: any) => Number(b?.proportion ?? 0) - Number(a?.proportion ?? 0))
        .map((item: any) => `${text(item?.name)}(${text(item?.proportion ?? 0)})`)
        .join(' ')
    }),
  },
]

const gridActions = [
  { code: 'add', label: '新增' },
  { code: 'edit', label: '修改', selection: 'one' as const },
  { code: 'remove', label: '删除', theme: 'danger' as const, selection: 'one' as const },
]

async function onAction(action: { code: string }, row?: Row): Promise<void> {
  if (action.code === 'add') {
    void router.push('/questionnaire/option-group/form')
    return
  }
  if (!row) return
  if (action.code === 'edit') {
    void router.push({ path: '/questionnaire/option-group/form', query: { id: text(row.id) } })
    return
  }
  if (action.code === 'remove') {
    if (!window.confirm('确认删除?')) return
    try {
      await apiClient.delete(`${REMOVE_API}?id=${encodeURIComponent(text(row.id))}`)
      await reload()
    } catch (e) {
      error.value = e instanceof Error ? e.message : String(e)
    }
  }
}

onMounted(() => void reload())
</script>
