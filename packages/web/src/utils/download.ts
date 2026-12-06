import { apiClient } from '@/api/client'

export function saveBlob(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}

/** 以 POST 表单请求导出接口并触发浏览器下载。 */
export async function exportForm(
  path: string,
  params: Record<string, string | undefined>,
  fileName: string,
): Promise<void> {
  const body = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value) body.set(key, value)
  })
  const blob = await apiClient.postFormBlob(path, body)
  saveBlob(blob, fileName)
}
