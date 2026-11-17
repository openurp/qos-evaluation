import type { JsonApiResource } from '@beangle/ems-app'
import { apiClient } from '@/api/client'

let cachedStudentId: string | null = null

/**
 * 当前登录学生 id：`openurp-starter-web` 的 `StudentWS`（按 Securities.user 查学生）。
 * mock e2e 拿不到数据时回落 '0'，保证请求仍落在被拦截的 /api 路径上。
 */
export async function getStudentId(): Promise<string> {
  if (cachedStudentId) return cachedStudentId
  try {
    const doc = await apiClient.get<JsonApiResource[]>('/students/index.jsonapi')
    const first = doc.data?.[0]
    cachedStudentId = first?.id ? String(first.id) : '0'
  } catch {
    cachedStudentId = '0'
  }
  return cachedStudentId
}

/** 拼接学生域 API 路径：`/student/{studentId}/xxx.jsonapi`。 */
export async function studentApi(path: string): Promise<string> {
  const id = await getStudentId()
  return `/student/${id}${path.startsWith('/') ? path : `/${path}`}`
}
