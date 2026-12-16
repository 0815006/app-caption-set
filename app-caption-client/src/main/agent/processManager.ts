/**
 * 内嵌 app-agent-core 生命周期托管：
 * 随机一次性 Token 注入、/health 指数退避轮询、退出兜底清理进程树（防 Windows 僵尸）。
 */
import { spawn, type ChildProcess } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { setTimeout as delay } from 'node:timers/promises'

export interface AgentLaunchOptions {
  /** 生产态 exe 绝对路径；开发态传 devCommand */
  exePath?: string
  /** 开发态命令（如 uv run python -m app_agent_core.main） */
  devCommand?: { command: string; args: string[]; cwd: string }
  port: number
  agentCoreDbPath: string
  workspaceRoots: string[]
  modelKey?: string
  healthTimeoutMs?: number
  fetchImpl?: typeof fetch
  spawnImpl?: typeof spawn
}

export interface AgentRuntimeInfo {
  baseUrl: string
  token: string
}

export function generateAgentToken(): string {
  return randomBytes(32).toString('hex')
}

export class AgentProcessManager {
  private child: ChildProcess | null = null
  private info: AgentRuntimeInfo | null = null

  get runtimeInfo(): AgentRuntimeInfo | null {
    return this.info
  }

  async start(options: AgentLaunchOptions): Promise<AgentRuntimeInfo> {
    await this.stop()
    const token = generateAgentToken()
    const env: NodeJS.ProcessEnv = {
      ...process.env,
      RUNTIME_MODE: 'client',
      HOST: '127.0.0.1',
      PORT: String(options.port),
      AGENT_CORE_TOKEN: token,
      DB_DIALECT: 'sqlite',
      AGENT_CORE_DB_PATH: options.agentCoreDbPath,
      WORKSPACE_ROOTS: JSON.stringify(options.workspaceRoots),
    }
    if (options.modelKey) {
      env.MODEL_API_KEY = options.modelKey // 仅注入子进程内存，不写日志/磁盘
    }
    const spawnFn = options.spawnImpl ?? spawn
    if (options.exePath) {
      this.child = spawnFn(options.exePath, [], { env, stdio: 'ignore', windowsHide: true })
    } else if (options.devCommand) {
      this.child = spawnFn(options.devCommand.command, options.devCommand.args, {
        env,
        cwd: options.devCommand.cwd,
        stdio: 'ignore',
        windowsHide: true,
        shell: process.platform === 'win32',
      })
    } else {
      throw new Error('必须提供 exePath（生产）或 devCommand（开发）')
    }
    const baseUrl = 'http://127.0.0.1:' + options.port
    await this.waitHealthy(baseUrl, options.healthTimeoutMs ?? 30000, options.fetchImpl ?? fetch)
    this.info = { baseUrl, token }
    return this.info
  }

  private async waitHealthy(
    baseUrl: string,
    timeoutMs: number,
    fetchImpl: typeof fetch,
  ): Promise<void> {
    const deadline = Date.now() + timeoutMs
    let backoff = 200
    while (Date.now() < deadline) {
      try {
        const response = await fetchImpl(baseUrl + '/health', {
          signal: AbortSignal.timeout(2000),
        })
        if (response.ok) return
      } catch {
        // 未就绪，退避重试
      }
      await delay(backoff)
      backoff = Math.min(backoff * 2, 2000)
    }
    await this.stop()
    throw new Error('内嵌 app-agent-core 在 ' + timeoutMs + 'ms 内未就绪（/health 探测失败）')
  }

  /** 优雅终止 + Windows taskkill 进程树兜底。 */
  async stop(): Promise<void> {
    const child = this.child
    this.child = null
    this.info = null
    if (!child || child.pid === undefined || child.exitCode !== null) return
    if (process.platform === 'win32') {
      await new Promise<void>((resolveStop) => {
        const killer = spawn('taskkill', ['/pid', String(child.pid), '/T', '/F'], {
          stdio: 'ignore',
          windowsHide: true,
        })
        killer.on('exit', () => resolveStop())
        killer.on('error', () => resolveStop())
      })
    } else {
      child.kill('SIGTERM')
      await delay(500)
      if (child.exitCode === null) child.kill('SIGKILL')
    }
  }
}
