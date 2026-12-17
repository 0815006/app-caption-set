import { httpDelete, httpGet, httpPost, httpPut, httpUpload } from '@/api/http'
import type { BatchFilesView, OpsBatch, OpsFileView } from '@/types/capacity'

export async function listBatches(systemId: number): Promise<OpsBatch[]> {
  return httpGet<OpsBatch[]>(`/ops/batches?systemId=${systemId}`)
}

export async function createBatch(payload: {
  systemId: number
  title: string
  periodId?: number | null
  captureWindow?: string
  operatorName?: string
  remark?: string
}): Promise<OpsBatch> {
  return httpPost<OpsBatch>('/ops/batches', payload)
}

export async function updateBatch(id: number, payload: { title: string }): Promise<OpsBatch> {
  return httpPut<OpsBatch>(`/ops/batches/${id}`, payload)
}

export async function listFiles(batchId: number): Promise<BatchFilesView> {
  return httpGet<BatchFilesView>(`/ops/batches/${batchId}/files`)
}

export async function uploadFile(
  batchId: number,
  file: File,
  options: { categoryId?: number | null; periodId?: number | null; captureWindow?: string; remark?: string },
): Promise<OpsFileView> {
  const form = new FormData()
  form.append('file', file)
  if (options.categoryId) form.append('categoryId', String(options.categoryId))
  if (options.periodId) form.append('periodId', String(options.periodId))
  if (options.captureWindow) form.append('captureWindow', options.captureWindow)
  if (options.remark) form.append('remark', options.remark)
  return httpUpload<OpsFileView>(`/ops/batches/${batchId}/files`, form)
}

export async function pasteFile(
  batchId: number,
  payload: { fileName: string; content: string; categoryId?: number | null; periodId?: number | null; captureWindow?: string; remark?: string },
): Promise<OpsFileView> {
  return httpPost<OpsFileView>(`/ops/batches/${batchId}/files`, payload)
}

export async function getFile(id: number): Promise<OpsFileView> {
  return httpGet<OpsFileView>(`/ops/files/${id}`)
}

export async function getFileContent(id: number): Promise<string> {
  return httpGet<string>(`/ops/files/${id}/content`)
}

export async function updateFile(
  id: number,
  payload: { content?: string; remark?: string },
): Promise<OpsFileView> {
  return httpPut<OpsFileView>(`/ops/files/${id}`, payload)
}

export async function deleteFile(id: number): Promise<void> {
  await httpDelete<void>(`/ops/files/${id}`)
}

export async function listFileVersions(id: number): Promise<unknown[]> {
  return httpGet<unknown[]>(`/ops/files/${id}/versions`)
}
