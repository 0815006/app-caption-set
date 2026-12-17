import { httpDelete, httpGet, httpPost, httpPut } from '@/api/http'
import type { ManagedSystem, SystemView } from '@/types/capacity'

export interface SystemPayload {
  name: string
  code: string
  businessLine?: string
  tier?: string
  owner?: string
  architecture?: string
  customMetricIds?: number[]
}

export async function listSystems(keyword = ''): Promise<ManagedSystem[]> {
  return httpGet<ManagedSystem[]>(`/systems${keyword ? `?keyword=${encodeURIComponent(keyword)}` : ''}`)
}

export async function getSystem(id: number): Promise<SystemView> {
  return httpGet<SystemView>(`/systems/${id}`)
}

export async function createSystem(payload: SystemPayload): Promise<SystemView> {
  return httpPost<SystemView>('/systems', payload)
}

export async function updateSystem(id: number, payload: SystemPayload): Promise<SystemView> {
  return httpPut<SystemView>(`/systems/${id}`, payload)
}

export async function deleteSystem(id: number): Promise<void> {
  await httpDelete<void>(`/systems/${id}`)
}
