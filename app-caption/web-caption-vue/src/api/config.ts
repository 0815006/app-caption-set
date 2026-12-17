import { httpDelete, httpGet, httpPost, httpPut } from '@/api/http'
import type { BusinessPeriod, FileCategory, MetricDefinition } from '@/types/capacity'

export async function listMetrics(): Promise<MetricDefinition[]> {
  return httpGet<MetricDefinition[]>('/config/metrics')
}

export async function createMetric(payload: Partial<MetricDefinition>): Promise<MetricDefinition> {
  return httpPost<MetricDefinition>('/config/metrics', payload)
}

export async function updateMetric(id: number, payload: Partial<MetricDefinition>): Promise<MetricDefinition> {
  return httpPut<MetricDefinition>(`/config/metrics/${id}`, payload)
}

export async function deleteMetric(id: number): Promise<void> {
  await httpDelete<void>(`/config/metrics/${id}`)
}

export async function listPeriods(): Promise<BusinessPeriod[]> {
  return httpGet<BusinessPeriod[]>('/config/periods')
}

export async function createPeriod(payload: Partial<BusinessPeriod>): Promise<BusinessPeriod> {
  return httpPost<BusinessPeriod>('/config/periods', payload)
}

export async function updatePeriod(id: number, payload: Partial<BusinessPeriod>): Promise<BusinessPeriod> {
  return httpPut<BusinessPeriod>(`/config/periods/${id}`, payload)
}

export async function deletePeriod(id: number): Promise<void> {
  await httpDelete<void>(`/config/periods/${id}`)
}

export async function listCategories(): Promise<FileCategory[]> {
  return httpGet<FileCategory[]>('/config/categories')
}

export async function createCategory(payload: Partial<FileCategory>): Promise<FileCategory> {
  return httpPost<FileCategory>('/config/categories', payload)
}

export async function updateCategory(id: number, payload: Partial<FileCategory>): Promise<FileCategory> {
  return httpPut<FileCategory>(`/config/categories/${id}`, payload)
}

export async function deleteCategory(id: number): Promise<void> {
  await httpDelete<void>(`/config/categories/${id}`)
}

export interface SkillDefinition {
  id: number
  code: string
  name: string
  role: string
  template: string
  enabled: boolean
  version: number
  updateTime: number
}

export interface SkillRevision {
  id: number
  skillId: number
  version: number
  template: string
  note: string
  createTime: number
}

export async function listSkills(): Promise<SkillDefinition[]> {
  return httpGet<SkillDefinition[]>('/config/skills')
}

export async function listSkillRevisions(id: number): Promise<SkillRevision[]> {
  return httpGet<SkillRevision[]>(`/config/skills/${id}/revisions`)
}

export async function publishSkill(id: number, payload: { role: string; template: string; note: string }): Promise<SkillDefinition> {
  return httpPost<SkillDefinition>(`/config/skills/${id}/publish`, payload)
}

export async function rollbackSkill(id: number, version: number, note: string): Promise<SkillDefinition> {
  return httpPost<SkillDefinition>(`/config/skills/${id}/rollback`, { version, note })
}

export interface ModelRoutingView {
  id: number
  name: string
  providerLabel: string
  modelName: string
  baseUrl: string
  hasApiKey: boolean
  tokenLimit: number
  chunkStrategy: string
  isPrimary: boolean
  enabled: boolean
  description: string
  priceInputPer1k: number
  priceOutputPer1k: number
  sortOrder: number
  updateTime: number
}

export interface ModelPayload {
  name: string
  providerLabel?: string
  modelName?: string
  baseUrl?: string
  apiKey?: string
  clearApiKey?: boolean
  tokenLimit?: number
  chunkStrategy?: string
  isPrimary?: boolean
  enabled?: boolean
  description?: string
  priceInputPer1k?: number
  priceOutputPer1k?: number
  sortOrder?: number
}

export async function listModels(): Promise<ModelRoutingView[]> {
  return httpGet<ModelRoutingView[]>('/config/models')
}

export async function createModel(payload: ModelPayload): Promise<ModelRoutingView> {
  return httpPost<ModelRoutingView>('/config/models', payload)
}

export async function updateModel(id: number, payload: ModelPayload): Promise<ModelRoutingView> {
  return httpPut<ModelRoutingView>(`/config/models/${id}`, payload)
}

export async function deleteModel(id: number): Promise<void> {
  await httpDelete<void>(`/config/models/${id}`)
}

export async function pingModel(id: number): Promise<{ success: boolean; latencyMs: number; message: string }> {
  return httpPost<{ success: boolean; latencyMs: number; message: string }>(`/config/models/${id}/ping`, {})
}

export async function getSettings(): Promise<Record<string, string>> {
  return httpGet<Record<string, string>>('/config/settings')
}

export async function saveSettings(payload: Record<string, string>): Promise<Record<string, string>> {
  return httpPut<Record<string, string>>('/config/settings', payload)
}

export async function getTokenUsage(from?: number, to?: number): Promise<Record<string, unknown>> {
  const params = new URLSearchParams()
  if (from) params.append('from', String(from))
  if (to) params.append('to', String(to))
  return httpGet<Record<string, unknown>>(`/config/token-usage${params.size ? `?${params.toString()}` : ''}`)
}
