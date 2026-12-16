/** 经 captionBridge 的本地仓储访问（渲染层不触库）。 */
import type { SessionIndexRow, WorkspaceRow } from '../types/bridge.d'

export function listSessions(): Promise<SessionIndexRow[]> {
  return window.captionBridge.listSessions()
}

export function upsertSession(sessionId: string, connectionMode: string, title: string, lastRunId: string): Promise<void> {
  return window.captionBridge.upsertSession({ sessionId, connectionMode, title, lastRunId })
}

export function listWorkspaces(): Promise<WorkspaceRow[]> {
  return window.captionBridge.listWorkspaces()
}

export function pickDirectory(): Promise<WorkspaceRow[]> {
  return window.captionBridge.pickDirectory()
}

export function setWorkspaceEnabled(id: number, enabled: boolean): Promise<WorkspaceRow[]> {
  return window.captionBridge.setWorkspaceEnabled(id, enabled)
}

export function setModelKey(provider: string, plainKey: string): Promise<void> {
  return window.captionBridge.setModelKey(provider, plainKey)
}

export function hasModelKey(provider: string): Promise<boolean> {
  return window.captionBridge.hasModelKey(provider)
}
