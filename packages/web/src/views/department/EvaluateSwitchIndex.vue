<template>
  <GridPage
    title="评教问卷开关"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    :actions="gridActions"
    @page-change="goto"
    @action="onAction"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">学年学期</span>
            <t-input v-model="search.semester" placeholder="请输入" clearable @enter="searchNow" />
          </label>
          <label class="query-field">
            <span class="query-field-label">问卷描述</span>
            <t-input v-model="search.questionnaire" placeholder="请输入" clearable @enter="searchNow" />
          </label>
          <label class="query-field">
            <span class="query-field-label">开关状态</span>
            <t-select
        v-model="search.opened"
        :options="openedOptions"
        placeholder="全部"
        clearable
      />
          </label>
          <div class="query-actions">
            <t-button variant="outline" @click="searchNow">查询</t-button>
          </div>
        </template>
  </GridPage>
</template>

<script setup lang="ts">
import { h, onMounted, reactive } from 'vue'
import { useRouter } from 'vue-router'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useList } from '@/composables/useList'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/department/evaluate-switch.jsonapi'
const router = useRouter()

const search = reactive({ semester: '', questionnaire: '', opened: '' })
const openedOptions = [
  { label: '开启', value: 'true' },
  { label: '关闭', value: 'false' },
]

function buildQuery(): Record<string, string> {
  const query: Record<string, string> = { orderBy: 'evaluateSwitch.id' }
  if (search.semester) query['evaluateSwitch.semester.id'] = search.semester
  if (search.questionnaire) query['evaluateSwitch.questionnaire.id'] = search.questionnaire
  if (search.opened) query['evaluateSwitch.opened'] = search.opened
  return query
}

const { rows, loading, error, page, reload, goto } = useList((params) =>
  apiClient.get(API, { ...params, query: buildQuery() }),
)

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

function pick(row: Row, ...paths: string[]): unknown {
  for (const path of paths) {
    let current: any = row
    for (const key of path.split('.')) {
      current = current === undefined || current === null ? undefined : current[key]
    }
    if (current !== undefined && current !== null && current !== '') return current
  }
  return undefined
}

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
    colKey: 'semesterCode',
    title: '学年学期',
    width: 130,
    cell: cell((_h, { row }) => text(pick(row as Row, 'semester.code', 'semesterCode'))),
  },
  {
    colKey: 'questionnaireDesc',
    title: '问卷描述',
    minWidth: 200,
    cell: cell((h, { row }) => {
      const r = row as Row
      const label = text(pick(r, 'questionnaire.description', 'questionnaire.title', 'questionnaireDesc'))
      const id = text(pick(r, 'questionnaire.id'))
      if (!id) return label
      return h(
        'a',
        {
          href: 'javascript:void(0)',
          onClick: (event: MouseEvent) => {
            event.preventDefault()
            void router.push({ path: '/questionnaire/questionnaire/info', query: { id } })
          },
        },
        label,
      )
    }),
  },
  {
    colKey: 'beginOn',
    title: '开始时间',
    width: 130,
    cell: cell((_h, { row }) => text((row as Row).beginOn)),
  },
  {
    colKey: 'endOn',
    title: '结束时间',
    width: 130,
    cell: cell((_h, { row }) => text((row as Row).endOn)),
  },
  {
    colKey: 'opened',
    title: '开关状态',
    width: 110,
    cell: cell((_h, { row }) => {
      const opened = pick(row as Row, 'opened')
      if (opened === undefined || opened === null || opened === '') return ''
      return opened === true || String(opened) === 'true' ? '开启' : '关闭'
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
    void router.push('/department/evaluate-switch/form')
    return
  }
  if (!row) return
  if (action.code === 'edit') {
    void router.push({ path: '/department/evaluate-switch/form', query: { id: text(row.id) } })
    return
  }
  if (action.code === 'remove') {
    if (!window.confirm('确认删除?')) return
    try {
      await apiClient.delete(`${API}?id=${encodeURIComponent(text(row.id))}`)
      await reload()
    } catch (e) {
      error.value = e instanceof Error ? e.message : String(e)
    }
  }
}

function searchNow(): void {
  page.pageNumber = 1
  void reload()
}

onMounted(() => void reload())
</script>
