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
  const meta = ref<Record<string, unknown>>({})
  const loading = ref(false)
  const error = ref('')
  const page = reactive<ListState>({ pageNumber: 1, pageSize: 20, total: 0 })
  /** 记住最近一次查询条件，翻页时沿用，避免 goto() 丢筛选。 */
  let lastQuery: ListParams['query']

  async function reload(overrides: ListParams = {}): Promise<void> {
    loading.value = true
    error.value = ''
    try {
      const hasQuery = Object.prototype.hasOwnProperty.call(overrides, 'query')
      if (hasQuery) {
        lastQuery = overrides.query
        page.pageNumber = 1
      }
      const params: ListParams = {
        pageNumber: page.pageNumber,
        pageSize: page.pageSize,
        ...overrides,
      }
      if (!hasQuery && lastQuery) params.query = lastQuery
      const doc = await load(params)
      rows.value = (doc.data ?? []).map((r, index) => {
        // 多数接口返回 JSON:API 资源；明细类接口（如 detail-evaluate-result）直接返回扁平对象。
        let row: Record<string, unknown>
        if (r && typeof r === 'object' && 'attributes' in r) {
          row = unwrapResource(r) as Record<string, unknown>
        } else {
          row = r as unknown as Record<string, unknown>
        }
        // 报表/汇总接口常返回没有 id 的扁平行，补一个稳定行键供 DataGrid 使用。
        if (row.id === undefined || row.id === null || row.id === '') {
          row = { ...row, id: `row-${page.pageNumber}-${index}` }
        }
        return row
      })
      meta.value = (doc.meta ?? {}) as Record<string, unknown>
      const pageMeta = doc.meta?.page
      if (pageMeta) {
        page.pageNumber = pageMeta.number
        page.pageSize = pageMeta.size
        page.total = pageMeta.total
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

  return { rows, meta, loading, error, page, reload, goto }
}

/** 直接按路径拉列表（大多数页面够用）。 */
export function useListPath(apiPath: string, query?: Record<string, string | number | boolean | undefined | null>) {
  return useList((params) =>
    apiClient.get<JsonApiResource[]>(apiPath, {
      ...params,
      query: { ...(query ?? {}), ...(params.query ?? {}) },
    }),
  )
}
