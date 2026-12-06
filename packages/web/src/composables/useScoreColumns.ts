import { computed, type ComputedRef, type Ref } from 'vue'
import type { DataGridColumn } from '@beangle/bui-vue'

export interface ScoreMetaItem {
  id: string | number
  name?: string
  contents?: string
  key?: string
}

/** 把后端 meta.questions / meta.indicators 转成 DataGrid 动态评分列。 */
export function useScoreColumns(
  meta: Ref<Record<string, unknown>>,
  key: 'questions' | 'indicators',
  prefix: 'q_' | 'i_',
): ComputedRef<DataGridColumn[]> {
  return computed(() => {
    const list = meta.value?.[key]
    if (!Array.isArray(list)) return []
    return (list as ScoreMetaItem[]).map((item, index) => ({
      colKey: `${prefix}${item.id}`,
      title: `评分${index + 1}`,
    }))
  })
}

/** 读取后端 meta 中 [{key,name}] 形式的列定义（grades/indicators/options）。 */
export function useMetaColumns(
  meta: Ref<Record<string, unknown>>,
  key: string,
): ComputedRef<DataGridColumn[]> {
  return computed(() => {
    const list = meta.value?.[key]
    if (!Array.isArray(list)) return []
    return (list as ScoreMetaItem[]).map((item, index) => ({
      colKey: String(item.key ?? item.id ?? index),
      title: String(item.name ?? item.key ?? ''),
    }))
  })
}

/** 按 meta.scoreColumns 数量生成 score1..scoreN 列。 */
export function useScoreCountColumns(
  meta: Ref<Record<string, unknown>>,
  prefix = 'score',
): ComputedRef<DataGridColumn[]> {
  return computed(() => {
    const size = Number(meta.value?.scoreColumns ?? 0)
    if (!Number.isFinite(size) || size <= 0) return []
    return Array.from({ length: size }, (_, index) => ({
      colKey: `${prefix}${index + 1}`,
      title: String(index + 1),
    }))
  })
}
