/** 白名单 IPC：严禁通用 SQL / 任意 Shell / 任意 FS；密钥只进不出。 */
import { dialog, ipcMain, type BrowserWindow } from 'electron'
import type { LocalRepository, SessionIndexRow, WorkspaceRow } from '../db/repository'
import type { SecretStore } from '../security/secretStore'
import type { AgentProcessManager } from '../agent/processManager'
import { findFreePort } from '../agent/portFinder'
import {
  buildLocalConnection,
  buildRemoteConnection,
  type ConnectionInfo,
} from '../agent/runtimeConfig'

export interface IpcDeps {
  repo: LocalRepository
  secrets: SecretStore
  agentManager: AgentProcessManager
  agentCoreDbPath: string
  /** 生产 exe 路径；开发态传 dev 启动命令 */
  launchTarget:
    | { kind: 'exe'; exePath: string }
    | { kind: 'dev'; command: string; args: string[]; cwd: string }
  mainWindow: () => BrowserWindow | null
}

export function registerIpcHandlers(deps: IpcDeps): void {
  ipcMain.handle('agent:getConnectionInfo', (): ConnectionInfo => {
    const mode = deps.repo.getPreference('connection_mode')
    if (mode === '"remote"') {
      const url = deps.repo.getPreference('remote_base_url')
      return buildRemoteConnection(url ? (JSON.parse(url) as string) : '')
    }
    return buildLocalConnection(deps.agentManager.runtimeInfo)
  })

  ipcMain.handle('agent:restartLocal', async (): Promise<ConnectionInfo> => {
    const port = await findFreePort()
    const modelKey = deps.secrets.readModelKeyForInjection('default')
    const target = deps.launchTarget
    const info = await deps.agentManager.start({
      ...(target.kind === 'exe'
        ? { exePath: target.exePath }
        : { devCommand: { command: target.command, args: target.args, cwd: target.cwd } }),
      port,
      agentCoreDbPath: deps.agentCoreDbPath,
      workspaceRoots: deps.repo.enabledWorkspacePaths(),
      ...(modelKey ? { modelKey } : {}),
    })
    return buildLocalConnection(info)
  })

  ipcMain.handle('workspace:pickDirectory', async (): Promise<WorkspaceRow[]> => {
    const win = deps.mainWindow()
    const result = win
      ? await dialog.showOpenDialog(win, { properties: ['openDirectory'] })
      : await dialog.showOpenDialog({ properties: ['openDirectory'] })
    if (!result.canceled && result.filePaths.length > 0) {
      deps.repo.addWorkspace(result.filePaths[0], '')
    }
    return deps.repo.listWorkspaces()
  })

  ipcMain.handle('workspace:list', (): WorkspaceRow[] => deps.repo.listWorkspaces())

  ipcMain.handle('workspace:setEnabled', (_event, id: number, enabled: boolean): WorkspaceRow[] => {
    deps.repo.setWorkspaceEnabled(id, enabled)
    return deps.repo.listWorkspaces()
  })

  ipcMain.handle('db:sessions:list', (): SessionIndexRow[] => deps.repo.listSessions())

  ipcMain.handle(
    'db:sessions:upsert',
    (_event, row: { sessionId: string; connectionMode: string; title: string; lastRunId: string }): void => {
      deps.repo.upsertSession(row)
    },
  )

  ipcMain.handle('db:preferences:get', (_event, key: string): string | null =>
    deps.repo.getPreference(key),
  )

  ipcMain.handle('db:preferences:set', (_event, key: string, valueJson: string): void => {
    deps.repo.setPreference(key, valueJson)
  })

  ipcMain.handle('secrets:setModelKey', (_event, provider: string, plainKey: string): void => {
    deps.secrets.setModelKey(provider, plainKey)
  })

  // 只回布尔，绝不下发明文 Key
  ipcMain.handle('secrets:hasModelKey', (_event, provider: string): boolean =>
    deps.secrets.hasModelKey(provider),
  )
}
