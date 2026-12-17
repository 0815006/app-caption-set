import { apiUrl, authHeaders, httpGet, httpPost, httpText } from '@/api/http'
import { httpDelete } from '@/api/http'
import { resumeRun } from '@/api/agent'
import type { AgentEvent } from '@/types/agent'
import type { AnalysisReport, PeriodBaseline, ReportDetail } from '@/types/capacity'

export interface AnalysisStatus {
  status: string
  runId: string
  sessionId: string
  analysisId: number | null
  errorMsg: string
}

export async function listReports(query: {
  systemId?: number | null
  periodId?: number | null
  categoryId?: string
  mode?: string
}): Promise<AnalysisReport[]> {
  const params = Object.entries(query)
    .filter(([, value]) => value !== undefined && value !== null && value !== '')
    .map(([key, value]) => `${key}=${encodeURIComponent(String(value))}`)
    .join('&')
  return httpGet<AnalysisReport[]>(`/analysis/reports${params ? `?${params}` : ''}`)
}

export async function getReport(id: number): Promise<ReportDetail> {
  return httpGet<ReportDetail>(`/analysis/reports/${id}`)
}

export async function exportReport(id: number): Promise<string> {
  return httpText(`/analysis/reports/${id}/export`)
}

export async function getReportDiff(id: number, otherId: number): Promise<Record<string, unknown>> {
  return httpGet<Record<string, unknown>>(`/analysis/reports/${id}/diff/${otherId}`)
}

export async function getTrend(
  systemId: number,
  metricCode: string,
  from?: number,
  to?: number,
): Promise<Record<string, unknown>[]> {
  const params = new URLSearchParams({ systemId: String(systemId), metricCode })
  if (from) params.append('from', String(from))
  if (to) params.append('to', String(to))
  return httpGet<Record<string, unknown>[]>(`/analysis/ledger/trend?${params.toString()}`)
}

export async function getAnalysisStatus(fileId: number): Promise<AnalysisStatus> {
  return httpGet<AnalysisStatus>(`/analysis/files/${fileId}/status`)
}

export async function cancelAnalysis(runId: string): Promise<void> {
  await httpPost<void>(`/analysis/runs/${runId}/cancel`, {})
}

export interface ResumeOutcome {
  archived: boolean
  reportId: number | null
  status: string
  runId: string
  sessionId: string
  seqNo: number
}

/** 断线恢复：先取文件状态得 runId，再向后端补发 afterSeqNo 之后的事件快照。 */
export async function resumeAnalysis(
  fileId: number,
  afterSeqNo: number,
  onEvent: (event: AgentEvent) => void,
): Promise<ResumeOutcome> {
  const status = await getAnalysisStatus(fileId)
  if (status.status === 'archived' && status.analysisId) {
    return {
      archived: true,
      reportId: status.analysisId,
      status: status.status,
      runId: status.runId,
      sessionId: status.sessionId,
      seqNo: afterSeqNo,
    }
  }
  if (!status.runId) {
    return {
      archived: false,
      reportId: status.analysisId ?? null,
      status: status.status,
      runId: status.runId,
      sessionId: status.sessionId,
      seqNo: afterSeqNo,
    }
  }
  const res = await resumeRun(status.runId, afterSeqNo)
  for (const event of res.events) onEvent(event)
  return {
    archived: false,
    reportId: null,
    status: res.status,
    runId: res.run_id,
    sessionId: res.session_id,
    seqNo: res.seq_no,
  }
}

export async function setBaseline(reportId: number): Promise<PeriodBaseline> {
  return httpPost<PeriodBaseline>(`/analysis/reports/${reportId}/baseline`, {})
}

export async function cancelBaseline(reportId: number): Promise<void> {
  await httpDelete<void>(`/analysis/reports/${reportId}/baseline`)
}

/** 单文件体检 POST SSE；同时声明 JSON，便于读取 409/429 错误正文。 */
export async function analyzeFile(
  fileId: number,
  onEvent: (event: AgentEvent) => void,
  signal?: AbortSignal,
): Promise<void> {
  const response = await fetch(apiUrl(`/analysis/files/${fileId}/run`), {
    method: 'POST',
    headers: { Accept: 'text/event-stream, application/json', ...authHeaders() },
    signal,
  })
  if (!response.ok || !response.body) {
    throw new Error(`分析请求失败: HTTP ${response.status}`)
  }
  const contentType = response.headers.get('content-type') ?? ''
  if (contentType.includes('application/json')) {
    const body = (await response.json()) as { message?: string }
    throw new Error(body.message ?? '分析请求失败')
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
