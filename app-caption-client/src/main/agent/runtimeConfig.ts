/** 渲染层连接信息：本机模式（动态端口 + 一次性 Token）或远端模式（登录态）。 */
import type { AgentRuntimeInfo } from './processManager'

export type ConnectionMode = 'local' | 'remote'

export interface ConnectionInfo {
  mode: ConnectionMode
  /** local: http://127.0.0.1:<port>；remote: 用户配置的 app-caption 地址 */
  baseUrl: string
  /** local: 一次性 AGENT_CORE_TOKEN（仅内存）；remote: 登录 Token（由渲染层持有） */
  token: string
  ready: boolean
}

export function buildLocalConnection(info: AgentRuntimeInfo | null): ConnectionInfo {
  return {
    mode: 'local',
    baseUrl: info?.baseUrl ?? '',
    token: info?.token ?? '',
    ready: info !== null,
  }
}

export function buildRemoteConnection(remoteBaseUrl: string): ConnectionInfo {
  return { mode: 'remote', baseUrl: remoteBaseUrl, token: '', ready: remoteBaseUrl !== '' }
}
