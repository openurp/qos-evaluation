<template>
  <GridPage
    title="过程评教查询"
    :rows="visibleRows"
    :columns="columns"
    :loading="loading"
    :error="error"
    :page="page"
    @page-change="goto"
  >
    <template #search>
      <div v-if="courses.length > 0" class="course-chips">
        <button
          v-for="course in courses"
          :key="course.key"
          type="button"
          class="course-chip"
          :class="{ active: course.key === activeKey }"
          @click="activeKey = course.key"
        >
          {{ course.label }}
          <span class="course-chip-count">{{ course.count }}</span>
        </button>
      </div>
      <span v-else class="empty-tip" style="padding: 0">暂无课程</span>
    </template>
  </GridPage>
</template>

<script setup lang="ts">
import { computed, h, onMounted, ref } from 'vue'
import type { DataGridColumn } from '@beangle/bui-vue'
import GridPage from '@/components/GridPage.vue'
import { useList } from '@/composables/useList'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/teacher/feedback.jsonapi'

const activeKey = ref('')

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

const { rows, loading, error, page, reload, goto } = useList(async (params) => {
  const doc = await apiClient.get(API, params)
  const data: any = doc.data
  const groups: Row[] = Array.isArray(data)
    ? data.flatMap((item: Row) => item.feedbacks ?? item.feedbackList ?? [item])
    : ((data?.feedbacks ?? []) as Row[])
  const flattened: Row[] = []
  for (const group of groups) {
    const key = text(group.id ?? pick(group, 'course.id')) || String(flattened.length)
    const label = `${text(pick(group, 'course.name'))} ${text(group.crn)}`.trim() || key
    const list: Row[] = Array.isArray(group.feedbacks) ? group.feedbacks : [group]
    list.forEach((item, index) => {
      flattened.push({
        type: 'feedback',
        id: String(item.id ?? `${key}_${index}`),
        attributes: {
          ...item,
          courseKey: key,
          courseLabel: label,
          seq: index + 1,
          grade: text(pick(item, 'grade', 'feedbackGrade')),
          contents: text(pick(item, 'contents', 'content')),
          updatedAt: text(pick(item, 'updatedAt', 'createdAt', 'evaluateAt')),
        },
      })
    })
  }
  return { ...doc, data: flattened as any }
})

const courses = computed(() => {
  const map = new Map<string, { key: string; label: string; count: number }>()
  for (const row of rows.value as Row[]) {
    const key = text(row.courseKey)
    const existing = map.get(key)
    if (existing) existing.count += 1
    else map.set(key, { key, label: text(row.courseLabel), count: 1 })
  }
  return [...map.values()]
})

const visibleRows = computed(() => {
  const all = rows.value as Row[]
  if (!activeKey.value) return all
  return all.filter((row) => text(row.courseKey) === activeKey.value)
})

type CellFn = NonNullable<DataGridColumn['cell']>
/** tdesign 运行时以 (h, params) 调用 column.cell，类型声明只有 params，这里做一次收窄。 */
const cell = (fn: (render: typeof h, params: { row: Row }) => unknown): CellFn => fn as unknown as CellFn

const columns: DataGridColumn[] = [
  { colKey: 'seq', title: '序号', width: 70 },
  { colKey: 'grade', title: '综合感受', width: 120 },
  {
    colKey: 'contents',
    title: '内容',
    minWidth: 320,
    cell: cell((_h, { row }) => text((row as Row).contents).replace(/\n/g, ' ')),
  },
  { colKey: 'updatedAt', title: '时间', width: 160 },
]

onMounted(() => {
  void reload().then(() => {
    if (!activeKey.value && courses.value.length > 0) activeKey.value = courses.value[0].key
  })
})
</script>

<style scoped>
.course-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  width: 100%;
}
.course-chip {
  border: 1px solid var(--td-component-border, #e7eaef);
  background: #fff;
  border-radius: 4px;
  padding: 4px 10px;
  cursor: pointer;
  font-size: 13px;
}
.course-chip.active {
  border-color: var(--td-brand-color, #0052d9);
  color: var(--td-brand-color, #0052d9);
  background: rgba(0, 82, 217, 0.06);
}
.course-chip-count {
  margin-left: 6px;
  background: var(--td-brand-color, #0052d9);
  color: #fff;
  border-radius: 8px;
  padding: 0 6px;
  font-size: 12px;
}
</style>
