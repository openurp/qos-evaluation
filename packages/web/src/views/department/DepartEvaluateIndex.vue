<template>
  <GridPage
    title="院系评教管理"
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
            <span class="query-field-label">工号</span>
            <t-input v-model="search.code" placeholder="请输入" clearable @enter="searchNow" />
          </label>
          <label class="query-field">
            <span class="query-field-label">姓名</span>
            <t-input v-model="search.name" placeholder="请输入" clearable @enter="searchNow" />
          </label>
          <label class="query-field">
            <span class="query-field-label">是否评教</span>
            <t-select
        v-model="search.passed"
        :options="passedOptions"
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

const API = '/department/depart-evaluates.jsonapi'
const router = useRouter()

const search = reactive({ semester: '', code: '', name: '', passed: '' })
const passedOptions = [
  { label: '已评', value: '1' },
  { label: '未评', value: '0' },
]

function buildQuery(): Record<string, string> {
  const query: Record<string, string> = {}
  if (search.semester) query['departEvaluate.semester.id'] = search.semester
  if (search.code) query['departEvaluate.teacher.staff.code'] = search.code
  if (search.name) query['departEvaluate.teacher.name'] = search.name
  if (search.passed) query['passed'] = search.passed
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

/** 与 FTL 的 b.boxcol 对应：勾选一行后 gridbar 的“评教”才可用。 */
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
    colKey: 'staffCode',
    title: '工号',
    width: 110,
    cell: cell((_h, { row }) => text(pick(row as Row, 'teacher.staff.code', 'staffCode', 'code'))),
  },
  {
    colKey: 'teacherName',
    title: '姓名',
    width: 110,
    cell: cell((_h, { row }) => text(pick(row as Row, 'teacher.name', 'teacherName', 'name'))),
  },
  {
    colKey: 'gender',
    title: '性别',
    width: 80,
    cell: cell((_h, { row }) => text(pick(row as Row, 'teacher.gender.name', 'genderName', 'gender'))),
  },
  {
    colKey: 'department',
    title: '所在院系',
    minWidth: 160,
    cell: cell((_h, { row }) =>
      text(pick(row as Row, 'teacher.department.name', 'department.name', 'departmentName')),
    ),
  },
  {
    colKey: 'evaluateState',
    title: '评教状态',
    minWidth: 110,
    cell: cell((_h, { row }) => {
      const score = pick(row as Row, 'totalScore')
      return score !== undefined && score !== null && score !== '' ? '已评' : '未评'
    }),
  },
  {
    colKey: 'totalScore',
    title: '评教总分',
    minWidth: 110,
    cell: cell((_h, { row }) => text(pick(row as Row, 'totalScore'))),
  },
]

/** 与 FTL gridbar 一致：评教（选中一行）。 */
const gridActions = [{ code: 'edit', label: '评教', selection: 'one' as const }]

function onAction(action: { code: string }, row?: Row): void {
  if (action.code === 'edit' && row) {
    void router.push({ path: '/department/depart-evaluate/form', query: { id: text(row.id) } })
  }
}

function searchNow(): void {
  page.pageNumber = 1
  void reload()
}

onMounted(() => void reload())
</script>
