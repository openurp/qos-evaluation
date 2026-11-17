import { reactive, ref } from 'vue'
import { unwrapResource, type EmsJsonApiListParams, type JsonApiDocument, type JsonApiResource } from '@beangle/ems-app'
import { apiClient } from '@/api/client'

export type ListParams = EmsJsonApiListParams
export type { JsonApiDocument, JsonApiResource }

export interface ListState {
  pageNumber: number
  pageSize: number
  total: number
}

/**
 * 列表页数据装载：对接 JSON:API 分页（`page[number]`/`page[size]`）。
 * mock e2e 与真环境共用同一路径，视图不感知数据来源。
 */
export function useList(load: (params: ListParams) => Promise<JsonApiDocument<JsonApiResource[]>>) {
  const rows = ref<Record<string, unknown>[]>([])
  const loading = ref(false)
  const error = ref('')
  const page = reactive<ListState>({ pageNumber: 1, pageSize: 20, total: 0 })

  async function reload(overrides: ListParams = {}): Promise<void> {
    loading.value = true
    error.value = ''
    try {
      const doc = await load({
        pageNumber: page.pageNumber,
        pageSize: page.pageSize,
        ...overrides,
      })
      rows.value = (doc.data ?? []).map((r) => unwrapResource(r) as Record<string, unknown>)
      const meta = doc.meta?.page
      if (meta) {
        page.pageNumber = meta.number
        page.pageSize = meta.size
        page.total = meta.total
      } else {
        page.total = rows.value.length
      }
    } catch (e) {
      error.value = e instanceof Error ? e.message : String(e)
      rows.value = []
    } finally {
      loading.value = false
    }
  }

  function goto(pageNumber: number): void {
    page.pageNumber = pageNumber
    void reload()
  }

  return { rows, loading, error, page, reload, goto }
}

/** 直接按路径拉列表（大多数页面够用）。 */
export function useListPath(apiPath: string, query?: Record<string, string | number | boolean | undefined | null>) {
  return useList((params) => apiClient.get<JsonApiResource[]>(apiPath, { ...params, query }))
}
