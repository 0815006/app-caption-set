/** 7 类 SSE 事件与公共信封（与 app-agent-core / java-caption-server 契约一致，无 any）。 */

export type AgentEventType =
  | 'thinking'
  | 'tool_call'
  | 'tool_result'
  | 'approval'
  | 'message'
  | 'error'
  | 'done'

export interface SseEnvelope {
  session_id: string
  run_id: string
  seq_no: number
  /** UTC 毫秒时间戳 */
  timestamp: number
  payload: Record<string, unknown>
}

export interface AgentEvent extends SseEnvelope {
  event_type: AgentEventType
}

export interface ErrorPayload {
  code: string
  message: string
  retryable: boolean
}

export interface ApprovalPayload {
  approval_id: string
  tool_name: string
  arguments: Record<string, unknown>
  risk_level: 'high' | 'medium'
  summary: string
}

export interface SessionInfo {
  session_id: string
  user_id: string
  tenant_id: string
  runtime_mode: string
  workspace_key: string
  created_at: number
}

export interface SessionRef {
  id: number
  sessionId: string
  userId: number
  tenantId: string
  title: string
  lastRunId: string
  createTime: number
  updateTime: number
}

export interface ResumeResponse {
  run_id: string
  session_id: string
  status: string
  seq_no: number
  pending_approvals: ApprovalPayload[]
  events: AgentEvent[]
}

export type RunStatus =
  | 'idle'
  | 'running'
  | 'paused_approval'
  | 'completed'
  | 'failed'
  | 'cancelled'

/** 后端统一响应体 */
export interface ApiResult<T> {
  code: number
  message: string
  data: T
  timestamp: number
}

export interface LoginData {
  token: string
  userId: number
  username: string
  displayName: string
  tenantId: string
  role: string
}

export interface UserInfo {
  userId: number
  username: string
  displayName: string
  tenantId: string
  role: string
}
