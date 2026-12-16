/** 智能体接口：sessions、fetch SSE 流式解析、cancel、approval、resume。 */
import { apiUrl, authHeaders, getToken, httpGet, httpPost } from '@/api/http'
import type {
  AgentEvent,
  AgentEventType,
  ResumeResponse,
  SessionInfo,
  SessionRef,
  SseEnvelope,
} from '@/types/agent'

const EVENT_TYPES: readonly AgentEventType[] = [
  'thinking',
  'tool_call',
  'tool_result',
  'approval',
  'message',
  'error',
  'done',
]

function isEventType(value: string): value is AgentEventType {
  return (EVENT_TYPES as readonly string[]).includes(value)
}

export async function createSession(workspaceKey = ''): Promise<SessionInfo> {
  return httpPost<SessionInfo>('/agent/sessions', { workspace_key: workspaceKey })
}

export async function listSessions(): Promise<SessionRef[]> {
  return httpGet<SessionRef[]>('/agent/sessions')
}

export async function cancelRun(runId: string): Promise<void> {
  await httpPost<unknown>(`/agent/runs/${runId}/cancel`, {})
}

export async function resumeRun(runId: string, afterSeqNo = 0): Promise<ResumeResponse> {
  return httpGet<ResumeResponse>(`/agent/runs/${runId}/resume?afterSeqNo=${afterSeqNo}`)
}

/** 解析单个 SSE 块（event: 行 + 多行 data: 拼接）。 */
function parseBlock(block: string): AgentEvent | null {
  let eventType = ''
  const dataLines: string[] = []
  for (const line of block.split('\n')) {
    if (line.startsWith('event: ')) {
      eventType = line.slice(7).trim()
    } else if (line.startsWith('data: ')) {
      dataLines.push(line.slice(6))
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice(5))
    }
  }
  if (!eventType || !isEventType(eventType) || dataLines.length === 0) {
    return null
  }
  try {
    const envelope = JSON.parse(dataLines.join('\n')) as SseEnvelope
    return { ...envelope, event_type: eventType }
  } catch {
    return null
  }
}

export interface SseCallbacks {
  onEvent: (event: AgentEvent) => void
  onError: (error: Error) => void
  onClose: () => void
}

/**
 * 原生 fetch + ReadableStream + TextDecoder 的 POST SSE 解析器：
 * 兼容断片拼接与多行 data:，AbortController 取消。
 */
async function streamSse(
  path: string,
  body: unknown,
  signal: AbortSignal,
  callbacks: SseCallbacks,
): Promise<void> {
  try {
    const response = await fetch(apiUrl(path), {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'text/event-stream',
        ...authHeaders(),
      },
      body: JSON.stringify(body),
      signal,
    })
    if (!response.ok || !response.body) {
      throw new Error(`SSE 连接失败: HTTP ${response.status}`)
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
        const event = parseBlock(block)
        if (event) callbacks.onEvent(event)
        boundary = buffer.indexOf('\n\n')
      }
    }
    callbacks.onClose()
  } catch (error) {
    if (signal.aborted) {
      callbacks.onClose()
      return
    }
    callbacks.onError(error instanceof Error ? error : new Error(String(error)))
  }
}

export function streamRun(
  sessionId: string,
  input: string,
  signal: AbortSignal,
  callbacks: SseCallbacks,
): Promise<void> {
  if (!getToken()) {
    callbacks.onError(new Error('未登录'))
    return Promise.resolve()
  }
  return streamSse('/agent/runs/stream', { session_id: sessionId, input }, signal, callbacks)
}

export function submitApproval(
  runId: string,
  approvalId: string,
  decision: 'approve' | 'reject',
  reason: string,
  signal: AbortSignal,
  callbacks: SseCallbacks,
): Promise<void> {
  return streamSse(
    `/agent/runs/${runId}/approval`,
    { approval_id: approvalId, decision, reason },
    signal,
    callbacks,
  )
}
