<template>
  <GridPage
    title="问卷信息"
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

const API = '/questionnaire/questionnaires/list.jsonapi'
const REMOVE_API = '/questionnaire/questionnaires.jsonapi'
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
    colKey: 'description',
    title: '问卷描述',
    minWidth: 320,
    cell: cell((h, { row }) => {
      const r = row as Row
      const label = text(r.description ?? r.title)
      return h(
        'a',
        {
          href: 'javascript:void(0)',
          onClick: (event: MouseEvent) => {
            event.preventDefault()
            void router.push({ path: '/questionnaire/questionnaire/info', query: { id: text(r.id) } })
          },
        },
        label,
      )
    }),
  },
  {
    colKey: 'beginOn',
    title: '有效期',
    minWidth: 220,
    cell: cell((_h, { row }) => {
      const r = row as Row
      const begin = text(r.beginOn)
      const end = text(r.endOn)
      return begin || end ? `${begin}~${end}` : ''
    }),
  },
]

/** 与 FTL gridbar 一致：新增 / 修改 / 删除。 */
const gridActions = [
  { code: 'add', label: '新增' },
  { code: 'edit', label: '修改', selection: 'one' as const },
  { code: 'remove', label: '删除', theme: 'danger' as const, selection: 'one' as const },
]

async function onAction(action: { code: string }, row?: Row): Promise<void> {
  if (action.code === 'add') {
    void router.push('/questionnaire/questionnaire/form')
    return
  }
  if (!row) return
  if (action.code === 'edit') {
    void router.push({ path: '/questionnaire/questionnaire/form', query: { id: text(row.id) } })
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
