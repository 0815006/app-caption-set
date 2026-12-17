import { httpGet } from '@/api/http'
import type { AlertTodo, ManagedSystem, AnalysisReport, SpecialEventCountdown } from '@/types/capacity'

export interface CockpitOverview {
  systems: ManagedSystem[]
  countdowns: SpecialEventCountdown[]
  riskTodos: AlertTodo[]
}

export interface CockpitSearchResult {
  systems: ManagedSystem[]
  reports: AnalysisReport[]
}

export interface ActivityItem {
  id: number
  time: number
  userId: number
  action: string
  targetType: string
  targetId: string
  status: string
  summary: string
  reportId: string | null
}

export async function getOverview(): Promise<CockpitOverview> {
  return httpGet<CockpitOverview>('/cockpit/overview')
}

export async function search(q: string): Promise<CockpitSearchResult> {
  return httpGet<CockpitSearchResult>(`/cockpit/search?q=${encodeURIComponent(q)}`)
}

export async function listActivities(limit = 20): Promise<ActivityItem[]> {
  return httpGet<ActivityItem[]>(`/cockpit/activities?limit=${limit}`)
}
