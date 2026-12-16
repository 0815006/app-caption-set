/** Electron 入口：单实例锁、迁移、拉起内嵌 Agent、建窗、退出清理。 */
import { join, resolve } from 'node:path'
import { app, BrowserWindow, safeStorage } from 'electron'
import { resolveAppPaths } from './paths'
import { openDatabase } from './db/connection'
import { runMigrations } from './db/migrator'
import { LocalRepository } from './db/repository'
import { SecretStore } from './security/secretStore'
import { AgentProcessManager } from './agent/processManager'
import { findFreePort } from './agent/portFinder'
import { registerIpcHandlers, type IpcDeps } from './ipc/registerHandlers'

const gotLock = app.requestSingleInstanceLock()
if (!gotLock) {
  app.quit()
} else {
  void bootstrap()
}

let mainWindow: BrowserWindow | null = null
const agentManager = new AgentProcessManager()

async function bootstrap(): Promise<void> {
  await app.whenReady()
  const paths = resolveAppPaths(app.getPath('userData'))

  // caption_db 迁移（失败阻断启动）
  const migrationsDir = app.isPackaged
    ? join(process.resourcesPath, 'migrations', 'caption_db', 'sqlite')
    : resolve(__dirname, '../../resources/migrations/caption_db/sqlite')
  const db = openDatabase(paths.captionDbPath)
  await runMigrations(db, migrationsDir, paths.backupsDir)
  const repo = new LocalRepository(db)
  const secrets = new SecretStore(repo, safeStorage)

  // 内嵌 agent-core 启动目标：生产 exe / 开发 Python 入口
  const launchTarget: IpcDeps['launchTarget'] = app.isPackaged
    ? { kind: 'exe', exePath: join(process.resourcesPath, 'agent-core', 'app-agent-core.exe') }
    : {
        kind: 'dev',
        command: resolve(__dirname, '../../../app-agent-core/.venv/Scripts/python.exe'),
        args: ['-m', 'app_agent_core.main'],
        cwd: resolve(__dirname, '../../../app-agent-core'),
      }

  registerIpcHandlers({
    repo,
    secrets,
    agentManager,
    agentCoreDbPath: paths.agentCoreDbPath,
    launchTarget,
    mainWindow: () => mainWindow,
  })

  // 拉起内嵌 Agent（授权目录为空时也可启动，工具层拒绝访问）
  try {
    const port = await findFreePort()
    const modelKey = secrets.readModelKeyForInjection('default')
    await agentManager.start({
      ...(launchTarget.kind === 'exe'
        ? { exePath: launchTarget.exePath }
        : {
            devCommand: {
              command: launchTarget.command,
              args: launchTarget.args,
              cwd: launchTarget.cwd,
            },
          }),
      port,
      agentCoreDbPath: paths.agentCoreDbPath,
      workspaceRoots: repo.enabledWorkspacePaths(),
      ...(modelKey ? { modelKey } : {}),
    })
  } catch (error) {
    // 不阻断窗口：渲染层显示未就绪状态并允许远端模式/重试
    console.error('内嵌 agent-core 启动失败:', error instanceof Error ? error.message : error)
  }

  mainWindow = new BrowserWindow({
    width: 1200,
    height: 800,
    webPreferences: {
      preload: join(__dirname, '../preload/index.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
    },
  })
  const devUrl = process.env.ELECTRON_RENDERER_URL
  if (devUrl) {
    void mainWindow.loadURL(devUrl)
  } else {
    void mainWindow.loadFile(join(__dirname, '../renderer/index.html'))
  }

  app.on('second-instance', () => {
    if (mainWindow) {
      if (mainWindow.isMinimized()) mainWindow.restore()
      mainWindow.focus()
    }
  })

  app.on('window-all-closed', () => {
    if (process.platform !== 'darwin') app.quit()
  })

  app.on('will-quit', (event) => {
    event.preventDefault()
    void agentManager.stop().finally(() => {
      db.close()
      app.exit(0)
    })
  })
}
