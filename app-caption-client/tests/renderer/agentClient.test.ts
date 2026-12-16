/** SSE 解析与本机/远端请求头切换单测。 */
import { describe, expect, it } from 'vitest'
import { AgentClient, buildRequestSpec, parseSseBlock } from '../../src/renderer/api/agentClient'
import type { ConnectionInfo } from '../../src/renderer/types/bridge.d'
import type { AgentEvent } from '../../src/renderer/types/agent'

const local: ConnectionInfo = {
  mode: 'local',
  baseUrl: 'http://127.0.0.1:54321',
  token: 'local-token',
  ready: true,
}
const remote: ConnectionInfo = {
  mode: 'remote',
  baseUrl: 'https://caption.example.com',
  token: '',
  ready: true,
}

describe('buildRequestSpec', () => {
  it('本机模式带 X-Agent-Token 与 /api/v1 前缀', () => {
    const spec = buildRequestSpec(local, null, '/sessions')
    expect(spec.url).toBe('http://127.0.0.1:54321/api/v1/sessions')
    expect(spec.headers['X-Agent-Token']).toBe('local-token')
  })

  it('远端模式带 Bearer 登录态与 /api/agent 前缀', () => {
    const spec = buildRequestSpec(remote, { loginToken: 'login-jwt' }, '/runs/stream')
    expect(spec.url).toBe('https://caption.example.com/api/agent/runs/stream')
    expect(spec.headers['Authorization']).toBe('Bearer login-jwt')
    expect(spec.headers['X-Agent-Token']).toBeUndefined()
  })
})

describe('parseSseBlock', () => {
  it('解析标准事件块', () => {
    const block =
      'event: message\ndata: {"session_id":"s","run_id":"r","seq_no":1,"timestamp":1700000000000,"payload":{"text":"hi"}}'
    const event = parseSseBlock(block)
    expect(event?.event_type).toBe('message')
    expect(event?.seq_no).toBe(1)
    expect(event?.payload['text']).toBe('hi')
  })

  it('多行 data 拼接与非法类型拒绝', () => {
    const multiline =
      'event: done\ndata: {"session_id":"s","run_id":"r",\ndata: "seq_no":2,"timestamp":1,"payload":{}}'
    expect(parseSseBlock(multiline)?.event_type).toBe('done')
    expect(parseSseBlock('event: unknown\ndata: {}')).toBeNull()
    expect(parseSseBlock('event: message\ndata: not-json')).toBeNull()
  })
})

function sseResponse(chunks: string[]): Response {
  const encoder = new TextEncoder()
  const stream = new ReadableStream<Uint8Array>({
    start(controller) {
      for (const chunk of chunks) controller.enqueue(encoder.encode(chunk))
      controller.close()
    },
  })
  return new Response(stream, {
    status: 200,
    headers: { 'Content-Type': 'text/event-stream' },
  })
}

describe('AgentClient SSE', () => {
  it('断片拼接跨 chunk 事件并按序回调', async () => {
    const full =
      'event: thinking\ndata: {"session_id":"s","run_id":"r","seq_no":1,"timestamp":1,"payload":{}}\n\n' +
      'event: done\ndata: {"session_id":"s","run_id":"r","seq_no":2,"timestamp":2,"payload":{"status":"completed"}}\n\n'
    const chunks = [full.slice(0, 40), full.slice(40, 120), full.slice(120)]
    const received: AgentEvent[] = []
    const client = new AgentClient(local, null, (async () => sseResponse(chunks)) as typeof fetch)
    await client.streamRun('s', 'hi', new AbortController().signal, {
      onEvent: (e) => received.push(e),
      onError: (e) => {
        throw e
      },
      onClose: () => undefined,
    })
    expect(received.map((e) => e.event_type)).toEqual(['thinking', 'done'])
  })

  it('resume 查询参数按模式区分', async () => {
    let capturedUrl = ''
    const fetchImpl = (async (url: string) => {
      capturedUrl = url
      return new Response(
        '{"run_id":"r","session_id":"s","status":"completed","seq_no":2,"pending_approvals":[],"events":[]}',
        { status: 200 },
      )
    }) as unknown as typeof fetch
    await new AgentClient(local, null, fetchImpl).resumeRun('r', 5)
    expect(capturedUrl).toContain('/api/v1/runs/r/resume?after_seq_no=5')
    await new AgentClient(remote, { loginToken: 't' }, fetchImpl).resumeRun('r', 5)
    expect(capturedUrl).toContain('/api/agent/runs/r/resume?afterSeqNo=5')
  })
})
