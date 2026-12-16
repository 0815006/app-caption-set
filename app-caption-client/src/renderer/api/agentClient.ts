/** 本机/远端双模式 HTTP + fetch SSE 解析器（cancel / approval / resume）。 */
import type {
  AgentEvent,
  AgentEventType,
  ResumeResponse,
  SessionInfo,
  SseEnvelope,
} from '../types/agent'
import type { ConnectionInfo } from '../types/bridge.d'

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

export interface RemoteAuth {
  /** app-caption 登录 Token（远端模式） */
  loginToken: string
}

/** 按连接模式生成路径前缀与认证头。 */
export function buildRequestSpec(
  connection: ConnectionInfo,
  remoteAuth: RemoteAuth | null,
  path: string,
): { url: string; headers: Record<string, string> } {
  if (connection.mode === 'local') {
    return {
      url: connection.baseUrl + '/api/v1' + path,
      headers: { 'X-Agent-Token': connection.token },
    }
  }
  return {
    url: connection.baseUrl + '/api/agent' + path,
    headers: remoteAuth ? { Authorization: 'Bearer ' + remoteAuth.loginToken } : {},
  }
}

export function parseSseBlock(block: string): AgentEvent | null {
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
  if (!eventType || !isEventType(eventType) || dataLines.length === 0) return null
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

export class AgentClient {
  constructor(
    private readonly connection: ConnectionInfo,
    private readonly remoteAuth: RemoteAuth | null = null,
    private readonly fetchImpl: typeof fetch = fetch,
  ) {}

  private spec(path: string): { url: string; headers: Record<string, string> } {
    return buildRequestSpec(this.connection, this.remoteAuth, path)
  }

  async createSession(): Promise<SessionInfo> {
    const { url, headers } = this.spec('/sessions')
    const response = await this.fetchImpl(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', ...headers },
      body: '{}',
    })
    if (!response.ok) throw new Error('创建会话失败: HTTP ' + response.status)
    return (await response.json()) as SessionInfo
  }

  async cancelRun(runId: string): Promise<void> {
    const { url, headers } = this.spec('/runs/' + runId + '/cancel')
    const response = await this.fetchImpl(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', ...headers },
      body: '{}',
    })
    if (!response.ok) throw new Error('取消失败: HTTP ' + response.status)
  }

  async resumeRun(runId: string, afterSeqNo = 0): Promise<ResumeResponse> {
    const query =
      this.connection.mode === 'local'
        ? '?after_seq_no=' + afterSeqNo
        : '?afterSeqNo=' + afterSeqNo
    const { url, headers } = this.spec('/runs/' + runId + '/resume' + query)
    const response = await this.fetchImpl(url, { headers })
    if (!response.ok) throw new Error('恢复查询失败: HTTP ' + response.status)
    return (await response.json()) as ResumeResponse
  }

  streamRun(sessionId: string, input: string, signal: AbortSignal, callbacks: SseCallbacks): Promise<void> {
    return this.streamSse('/runs/stream', { session_id: sessionId, input }, signal, callbacks)
  }

  submitApproval(
    runId: string,
    approvalId: string,
    decision: 'approve' | 'reject',
    reason: string,
    signal: AbortSignal,
    callbacks: SseCallbacks,
  ): Promise<void> {
    return this.streamSse(
      '/runs/' + runId + '/approval',
      { approval_id: approvalId, decision, reason },
      signal,
      callbacks,
    )
  }

  private async streamSse(
    path: string,
    body: unknown,
    signal: AbortSignal,
    callbacks: SseCallbacks,
  ): Promise<void> {
    try {
      const { url, headers } = this.spec(path)
      const response = await this.fetchImpl(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream', ...headers },
        body: JSON.stringify(body),
        signal,
      })
      if (!response.ok || !response.body) {
        throw new Error('SSE 连接失败: HTTP ' + response.status)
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
          const event = parseSseBlock(buffer.slice(0, boundary))
          buffer = buffer.slice(boundary + 2)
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
}
