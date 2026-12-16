/** window.captionBridge 类型声明（与 preload 契约一致，无 any）。 */
export interface WorkspaceRow {
  id: number
  dir_path: string
  alias: string
  enabled: number
  created_at: number
}

export interface SessionIndexRow {
  session_id: string
  connection_mode: string
  title: string
  last_run_id: string
  created_at: number
  updated_at: number
}

export interface ConnectionInfo {
  mode: 'local' | 'remote'
  baseUrl: string
  token: string
  ready: boolean
}

export interface CaptionBridge {
  getConnectionInfo(): Promise<ConnectionInfo>
  restartLocal(): Promise<ConnectionInfo>
  pickDirectory(): Promise<WorkspaceRow[]>
  listWorkspaces(): Promise<WorkspaceRow[]>
  setWorkspaceEnabled(id: number, enabled: boolean): Promise<WorkspaceRow[]>
  listSessions(): Promise<SessionIndexRow[]>
  upsertSession(row: {
    sessionId: string
    connectionMode: string
    title: string
    lastRunId: string
  }): Promise<void>
  getPreference(key: string): Promise<string | null>
  setPreference(key: string, valueJson: string): Promise<void>
  setModelKey(provider: string, plainKey: string): Promise<void>
  hasModelKey(provider: string): Promise<boolean>
}

declare global {
  interface Window {
    captionBridge: CaptionBridge
  }
}
