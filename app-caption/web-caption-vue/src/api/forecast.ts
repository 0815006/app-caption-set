import { apiUrl, authHeaders, httpDelete, httpGet, httpPost, httpPut } from '@/api/http'
import type { AgentEvent } from '@/types/agent'
import type { AlertRule, AlertTodo, ForecastResult, PeriodBaseline, SpecialEventCountdown } from '@/types/capacity'

export interface ForecastPayload {
  systemId: number
  baselinePeriodId: number
  countdownId?: number | null
  eventName?: string
  growthMode: 'OVERALL' | 'QUERY' | 'ACCOUNT' | 'TARGET_TPS'
  growthValue?: number
  targetTps?: number
  targetConcurrency?: number
  architectureChange?: string
  scenarioFloatPct?: number
}

export async function listBaselines(systemId?: number): Promise<PeriodBaseline[]> {
  return httpGet<PeriodBaseline[]>(`/analysis/baselines${systemId ? `?systemId=${systemId}` : ''}`)
}

export async function runForecast(
  payload: ForecastPayload,
  onEvent: (event: AgentEvent) => void,
  signal?: AbortSignal,
): Promise<void> {
  await streamSsePost('/forecast/run', payload, onEvent, signal)
}

export async function runCompare(
  payload: { systemId: number; periodIds: number[] },
  onEvent: (event: AgentEvent) => void,
  signal?: AbortSignal,
): Promise<void> {
  await streamSsePost('/forecast/compares', payload, onEvent, signal)
}

async function streamSsePost(
  path: string,
  payload: unknown,
  onEvent: (event: AgentEvent) => void,
  signal?: AbortSignal,
): Promise<void> {
  const response = await fetch(apiUrl(path), {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream, application/json',
      ...authHeaders(),
    },
    body: JSON.stringify(payload),
    signal,
  })
  if (!response.ok || !response.body) throw new Error(`流式请求失败: HTTP ${response.status}`)
  const contentType = response.headers.get('content-type') ?? ''
  if (contentType.includes('application/json')) {
    const body = (await response.json()) as { message?: string }
    throw new Error(body.message ?? '流式请求失败')
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    let boundary = buffer.indexOf('\n\n')
    while (boundary >= 0) {
      const block = buffer.slice(0, boundary)
      buffer = buffer.slice(boundary + 2)
      const event = parseEvent(block)
      if (event) onEvent(event)
      boundary = buffer.indexOf('\n\n')
    }
  }
}

function parseEvent(block: string): AgentEvent | null {
  let type = ''
  const dataLines: string[] = []
  for (const line of block.split('\n')) {
    if (line.startsWith('event: ')) type = line.slice(7).trim()
    else if (line.startsWith('data: ')) dataLines.push(line.slice(6))
    else if (line.startsWith('data:')) dataLines.push(line.slice(5))
  }
  if (!type || dataLines.length === 0) return null
  try {
    return { ...(JSON.parse(dataLines.join('\n')) as AgentEvent), event_type: type as AgentEvent['event_type'] }
  } catch {
    return null
  }
}

export async function listCountdowns(systemId?: number): Promise<SpecialEventCountdown[]> {
  const all = await httpGet<SpecialEventCountdown[]>('/forecast/countdowns')
  return systemId ? all.filter((item) => item.systemId === systemId) : all
}

export async function createCountdown(payload: { systemId: number; eventName: string; targetDate: number; targetMultiplier: number }): Promise<SpecialEventCountdown> {
  return httpPost<SpecialEventCountdown>('/forecast/countdowns', payload)
}

export async function updateCountdown(id: number, payload: { systemId: number; eventName: string; targetDate: number; targetMultiplier: number }): Promise<SpecialEventCountdown> {
  return httpPut<SpecialEventCountdown>(`/forecast/countdowns/${id}`, payload)
}

export async function deleteCountdown(id: number): Promise<void> {
  await httpDelete<void>(`/forecast/countdowns/${id}`)
}

export async function listAlertRules(): Promise<AlertRule[]> {
  return httpGet<AlertRule[]>('/forecast/alert-rules')
}

export async function createAlertRule(payload: Partial<AlertRule>): Promise<AlertRule> {
  return httpPost<AlertRule>('/forecast/alert-rules', payload)
}

export async function updateAlertRule(id: number, payload: Partial<AlertRule>): Promise<AlertRule> {
  return httpPut<AlertRule>(`/forecast/alert-rules/${id}`, payload)
}

export async function deleteAlertRule(id: number): Promise<void> {
  await httpDelete<void>(`/forecast/alert-rules/${id}`)
}

export async function listTodos(status = 'open'): Promise<AlertTodo[]> {
  return httpGet<AlertTodo[]>(`/forecast/todos?status=${status}`)
}

export async function closeTodo(id: number): Promise<void> {
  await httpPost<void>(`/forecast/todos/${id}/close`, {})
}

export async function listForecastRuns(): Promise<ForecastResult[]> {
  return httpGet<ForecastResult[]>('/forecast/runs')
}
