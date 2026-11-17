import { EmsJsonApiClient, type EmsJsonApiListParams } from '@beangle/ems-app'
import { sessionService } from '@/auth'

/**
 * JSON:API 客户端：协议细节（内容协商、`page[...]`/`filter[...]` 查询构建、
 * 401 → 跳登录、blob 下载）在 `@beangle/ems-app` 的 `EmsJsonApiClient` 中，
 * 这里只绑定本应用的业务前缀与会话。
 */
export type ListParams = EmsJsonApiListParams

export { JsonApiRequestError } from '@beangle/ems-app'
export type {
  JsonApiDocument,
  JsonApiError,
  JsonApiMeta,
  JsonApiRelationship,
  JsonApiResource,
} from '@beangle/ems-app'

/** 评教业务接口（`/api/qos/evaluation`）。 */
export const apiClient = new EmsJsonApiClient({ basePath: '/api/qos/evaluation', session: sessionService })

/** 平台 / 基础数据接口（不带业务前缀）。 */
export const rootApiClient = new EmsJsonApiClient({ session: sessionService })
