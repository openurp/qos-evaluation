<template>
  <GridPage
    title="学生问卷评教开关"
    :rows="rows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    :actions="gridActions"
    @page-change="goto"
    @search="search"
    @action="onAction"
  >
    <template #search>
          <label class="query-field">
            <span class="query-field-label">学年学期</span>
            <t-input v-model="semesterId" placeholder="请输入" clearable />
          </label>
          <label class="query-field">
            <span class="query-field-label">开关状态</span>
            <t-select v-model="opened" :options="openedOptions" placeholder="全部" clearable />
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
const { rows, loading, error, page, reload, goto } = useListPath(
  '/admin/std-evaluate-switch.jsonapi',
)

const semesterId = ref('')
const opened = ref('')

const openedOptions = [
  { label: '开放', value: '1' },
  { label: '关闭', value: '0' },
]

const columns: DataGridColumn[] = [
  { colKey: 'semesterCode', title: '学年学期' },
  { colKey: 'opened', title: '开放状态' },
  { colKey: 'beginAt', title: '开始时间' },
  { colKey: 'endAt', title: '结束时间' },
  { colKey: 'setClazzCount', title: '已设置问卷课程数' },
  { colKey: 'unsetClazzCount', title: '未设置问卷课程数' },
]

const gridActions = [
  { code: 'add', label: '新增', theme: 'primary' as const },
  { code: 'form', label: '编辑', selection: 'one' as const },
  { code: 'info', label: '查看', selection: 'one' as const },
]

function search(): void {
  void reload({
    query: {
      'semester.id': semesterId.value || undefined,
      'evaluateSwitch.opened': opened.value || undefined,
    },
  })
}

function createNew(): void {
  void router.push('/admin/std-evaluate-switch/form')
}

function onAction(action: { code: string }, row?: Record<string, unknown>) {
  const id = row ? `?id=${row.id}` : ''
  if (action.code === 'add') {
    createNew()
  } else if (action.code === 'form') {
    void router.push(`/admin/std-evaluate-switch/form${id}`)
  } else if (action.code === 'info') {
    void router.push(`/admin/std-evaluate-switch/info${id}`)
  }
}

onMounted(() => void reload())
</script>
