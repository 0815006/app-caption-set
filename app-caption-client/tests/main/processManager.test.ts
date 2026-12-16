/** 端口分配、Token 随机性、/health 就绪探测与退出清理测试（Mock HTTP + 真实子进程）。 */
import { createServer, type Server } from 'node:http'
import { spawn } from 'node:child_process'
import { describe, expect, it } from 'vitest'
import { findFreePort } from '../../src/main/agent/portFinder'
import {
  AgentProcessManager,
  generateAgentToken,
} from '../../src/main/agent/processManager'
import { buildLocalConnection, buildRemoteConnection } from '../../src/main/agent/runtimeConfig'

describe('portFinder', () => {
  it('分配可用回环端口且两次不同', async () => {
    const p1 = await findFreePort()
    const p2 = await findFreePort()
    expect(p1).toBeGreaterThan(0)
    expect(p2).toBeGreaterThan(0)
    expect(p1).not.toBe(p2)
  })
})

describe('token', () => {
  it('64 位 hex 且两次随机不同', () => {
    const t1 = generateAgentToken()
    const t2 = generateAgentToken()
    expect(t1).toMatch(/^[0-9a-f]{64}$/)
    expect(t1).not.toBe(t2)
  })
})

function startMockHealth(port: number, healthyAfterCalls = 1): Promise<{ server: Server; calls: () => number }> {
  let calls = 0
  const server = createServer((req, res) => {
    calls += 1
    if (req.url === '/health' && calls >= healthyAfterCalls) {
      res.writeHead(200, { 'Content-Type': 'application/json' })
      res.end('{"status":"ok"}')
    } else {
      res.writeHead(503)
      res.end()
    }
  })
  return new Promise((resolveReady) => {
    server.listen(port, '127.0.0.1', () => resolveReady({ server, calls: () => calls }))
  })
}

describe('AgentProcessManager', () => {
  it('轮询 /health 直至就绪并返回连接信息（含退避重试）', async () => {
    const port = await findFreePort()
    const mock = await startMockHealth(port, 3) // 前两次 503，第三次 200
    const manager = new AgentProcessManager()
    try {
      const info = await manager.start({
        devCommand: {
          command: process.execPath,
          args: ['-e', 'setTimeout(() => {}, 60000)'],
          cwd: process.cwd(),
        },
        port,
        agentCoreDbPath: 'unused.sqlite',
        workspaceRoots: [],
        healthTimeoutMs: 10000,
      })
      expect(info.baseUrl).toBe('http://127.0.0.1:' + port)
      expect(info.token).toMatch(/^[0-9a-f]{64}$/)
      expect(mock.calls()).toBeGreaterThanOrEqual(3)
    } finally {
      await manager.stop()
      mock.server.close()
    }
  }, 20000)

  it('超时未就绪抛出明确错误并清理子进程', async () => {
    const port = await findFreePort() // 无服务监听
    const manager = new AgentProcessManager()
    let spawnedPid: number | undefined
    await expect(
      manager.start({
        devCommand: {
          command: process.execPath,
          args: ['-e', 'setTimeout(() => {}, 60000)'],
          cwd: process.cwd(),
        },
        port,
        agentCoreDbPath: 'unused.sqlite',
        workspaceRoots: [],
        healthTimeoutMs: 1500,
        spawnImpl: ((cmd: string, args: string[], opts: object) => {
          const child = spawn(cmd, args, opts as never)
          spawnedPid = child.pid
          return child
        }) as typeof spawn,
      }),
    ).rejects.toThrow(/未就绪/)
    expect(spawnedPid).toBeDefined()
    // 子进程已被兜底清理（Windows taskkill / POSIX SIGKILL）
    await new Promise((r) => setTimeout(r, 300))
    let alive = true
    try {
      process.kill(spawnedPid as number, 0)
    } catch {
      alive = false
    }
    expect(alive).toBe(false)
  }, 20000)

  it('stop 后运行信息清空', async () => {
    const port = await findFreePort()
    const mock = await startMockHealth(port)
    const manager = new AgentProcessManager()
    await manager.start({
      devCommand: {
        command: process.execPath,
        args: ['-e', 'setTimeout(() => {}, 60000)'],
        cwd: process.cwd(),
      },
      port,
      agentCoreDbPath: 'unused.sqlite',
      workspaceRoots: [],
      healthTimeoutMs: 10000,
    })
    expect(manager.runtimeInfo).not.toBeNull()
    await manager.stop()
    expect(manager.runtimeInfo).toBeNull()
    mock.server.close()
  }, 20000)
})

describe('runtimeConfig', () => {
  it('local 连接信息与 remote 连接信息', () => {
    const local = buildLocalConnection({ baseUrl: 'http://127.0.0.1:1234', token: 'abc' })
    expect(local).toEqual({ mode: 'local', baseUrl: 'http://127.0.0.1:1234', token: 'abc', ready: true })
    expect(buildLocalConnection(null).ready).toBe(false)
    const remote = buildRemoteConnection('https://caption.example.com')
    expect(remote.mode).toBe('remote')
    expect(remote.token).toBe('')
    expect(remote.ready).toBe(true)
  })
})
