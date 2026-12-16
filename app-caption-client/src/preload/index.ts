/** contextBridge 强类型桥接：渲染层只见 captionBridge，无 Node 能力。 */
import { contextBridge, ipcRenderer } from 'electron'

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

const bridge = {
  getConnectionInfo: (): Promise<ConnectionInfo> => ipcRenderer.invoke('agent:getConnectionInfo'),
  restartLocal: (): Promise<ConnectionInfo> => ipcRenderer.invoke('agent:restartLocal'),
  pickDirectory: (): Promise<WorkspaceRow[]> => ipcRenderer.invoke('workspace:pickDirectory'),
  listWorkspaces: (): Promise<WorkspaceRow[]> => ipcRenderer.invoke('workspace:list'),
  setWorkspaceEnabled: (id: number, enabled: boolean): Promise<WorkspaceRow[]> =>
    ipcRenderer.invoke('workspace:setEnabled', id, enabled),
  listSessions: (): Promise<SessionIndexRow[]> => ipcRenderer.invoke('db:sessions:list'),
  upsertSession: (row: {
    sessionId: string
    connectionMode: string
    title: string
    lastRunId: string
  }): Promise<void> => ipcRenderer.invoke('db:sessions:upsert', row),
  getPreference: (key: string): Promise<string | null> =>
    ipcRenderer.invoke('db:preferences:get', key),
  setPreference: (key: string, valueJson: string): Promise<void> =>
    ipcRenderer.invoke('db:preferences:set', key, valueJson),
  setModelKey: (provider: string, plainKey: string): Promise<void> =>
    ipcRenderer.invoke('secrets:setModelKey', provider, plainKey),
  hasModelKey: (provider: string): Promise<boolean> =>
    ipcRenderer.invoke('secrets:hasModelKey', provider),
}

export type CaptionBridge = typeof bridge

contextBridge.exposeInMainWorld('captionBridge', bridge)
