import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import {
  cancelRun,
  createSession,
  listSessions,
  resumeRun,
  streamRun,
  submitApproval,
} from '@/api/agent'
import type {
  AgentEvent,
  ApprovalPayload,
  RunStatus,
  SessionRef,
} from '@/types/agent'

export const useAgentStore = defineStore('agent', () => {
  const sessions = ref<SessionRef[]>([])
  const sessionsLoading = ref(false)
  const currentSessionId = ref('')
  const currentRunId = ref('')
  const events = ref<AgentEvent[]>([])
  const status = ref<RunStatus>('idle')
  const pendingApproval = ref<ApprovalPayload | null>(null)
  const errorMessage = ref('')
  let controller: AbortController | null = null

  const streaming = computed(() => status.value === 'running')

  async function loadSessions(): Promise<void> {
    sessionsLoading.value = true
    try {
      sessions.value = await listSessions()
    } finally {
      sessionsLoading.value = false
    }
  }

  async function newSession(): Promise<void> {
    const info = await createSession()
    currentSessionId.value = info.session_id
    events.value = []
    status.value = 'idle'
    await loadSessions()
  }

  function selectSession(sessionId: string): void {
    currentSessionId.value = sessionId
    events.value = []
    status.value = 'idle'
    pendingApproval.value = null
  }

  function handleEvent(event: AgentEvent): void {
    currentRunId.value = event.run_id
    if (event.event_type === 'message') {
      const last = events.value[events.value.length - 1]
      const isDelta = last && last.event_type === 'message' && !last.payload['final']
      if (isDelta && last.run_id === event.run_id && !event.payload['final']) {
        last.payload = { text: String(last.payload['text'] ?? '') + String(event.payload['text'] ?? '') }
        return
      }
    }
    events.value.push(event)
    if (event.event_type === 'approval') {
      pendingApproval.value = event.payload as unknown as ApprovalPayload
      status.value = 'paused_approval'
    } else if (event.event_type === 'done') {
      status.value = 'completed'
    } else if (event.event_type === 'error') {
      status.value = 'failed'
      errorMessage.value = String(event.payload['message'] ?? '运行失败')
    }
  }

  async function send(input: string): Promise<void> {
    if (!currentSessionId.value) {
      await newSession()
    }
    errorMessage.value = ''
    status.value = 'running'
    controller = new AbortController()
    await streamRun(currentSessionId.value, input, controller.signal, {
      onEvent: handleEvent,
      onError: (error) => {
        status.value = 'failed'
        errorMessage.value = error.message
      },
      onClose: () => {
        if (status.value === 'running') status.value = 'completed'
      },
    })
  }

  async function stop(): Promise<void> {
    controller?.abort()
    if (currentRunId.value) {
      await cancelRun(currentRunId.value)
    }
    status.value = 'cancelled'
  }

  async function decide(decision: 'approve' | 'reject', reason = ''): Promise<void> {
    const approval = pendingApproval.value
    if (!approval || !currentRunId.value) return
    pendingApproval.value = null
    status.value = 'running'
    controller = new AbortController()
    await submitApproval(
      currentRunId.value,
      approval.approval_id,
      decision,
      reason,
      controller.signal,
      {
        onEvent: handleEvent,
        onError: (error) => {
          status.value = 'failed'
          errorMessage.value = error.message
        },
        onClose: () => {
          if (status.value === 'running') status.value = 'completed'
        },
      },
    )
  }

  async function recover(): Promise<void> {
    if (!currentRunId.value) return
    const lastSeq = events.value[events.value.length - 1]?.seq_no ?? 0
    const state = await resumeRun(currentRunId.value, lastSeq)
    status.value = state.status as RunStatus
    for (const event of state.events) {
      handleEvent(event)
    }
    if (state.pending_approvals.length > 0) {
      pendingApproval.value = state.pending_approvals[0]
    }
  }

  return {
    sessions,
    sessionsLoading,
    currentSessionId,
    currentRunId,
    events,
    status,
    pendingApproval,
    errorMessage,
    streaming,
    loadSessions,
    newSession,
    selectSession,
    send,
    stop,
    decide,
    recover,
  }
})
