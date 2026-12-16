<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import ApprovalModal from '../components/ApprovalModal.vue'
import EventStreamPanel from '../components/EventStreamPanel.vue'
import SettingsDrawer from '../components/SettingsDrawer.vue'
import { AgentClient } from '../api/agentClient'
import { upsertSession } from '../api/localStore'
import { useConnectionStore } from '../stores/connectionStore'
import type { AgentEvent, ApprovalPayload, RunStatus } from '../types/agent'

const store = useConnectionStore()
const settingsVisible = ref(false)
const input = ref('')
const events = ref<AgentEvent[]>([])
const status = ref<RunStatus>('idle')
const pendingApproval = ref<ApprovalPayload | null>(null)
const errorMessage = ref('')
const sessionId = ref('')
const runId = ref('')
let controller: AbortController | null = null

const streaming = computed(() => status.value === 'running')

onMounted(async () => {
  try {
    await store.refresh()
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '初始化失败'
  }
})

function makeClient(): AgentClient {
  return new AgentClient(
    store.connection,
    store.connection.mode === 'remote'
      ? { loginToken: store.remoteLoginToken }
      : null,
  )
}

function handleEvent(event: AgentEvent): void {
  runId.value = event.run_id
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

const callbacks = {
  onEvent: handleEvent,
  onError: (error: Error) => {
    status.value = 'failed'
    errorMessage.value = error.message
  },
  onClose: () => {
    if (status.value === 'running') status.value = 'completed'
  },
}

async function send(): Promise<void> {
  const text = input.value.trim()
  if (!text || streaming.value || !store.ready) return
  input.value = ''
  errorMessage.value = ''
  status.value = 'running'
  const client = makeClient()
  try {
    if (!sessionId.value) {
      const session = await client.createSession()
      sessionId.value = session.session_id
      await upsertSession(session.session_id, store.connection.mode, text.slice(0, 40), '')
    }
    controller = new AbortController()
    await client.streamRun(sessionId.value, text, controller.signal, callbacks)
    if (runId.value) {
      await upsertSession(sessionId.value, store.connection.mode, text.slice(0, 40), runId.value)
    }
  } catch (error) {
    status.value = 'failed'
    errorMessage.value = error instanceof Error ? error.message : '发送失败'
  }
}

async function stop(): Promise<void> {
  controller?.abort()
  if (runId.value) {
    try {
      await makeClient().cancelRun(runId.value)
    } catch (error) {
      ElMessage.error(error instanceof Error ? error.message : '取消失败')
    }
  }
  status.value = 'cancelled'
}

async function decide(decision: 'approve' | 'reject', reason: string): Promise<void> {
  const approval = pendingApproval.value
  if (!approval || !runId.value) return
  pendingApproval.value = null
  status.value = 'running'
  controller = new AbortController()
  await makeClient().submitApproval(
    runId.value,
    approval.approval_id,
    decision,
    reason,
    controller.signal,
    callbacks,
  )
}

async function recover(): Promise<void> {
  if (!runId.value) return
  const lastSeq = events.value[events.value.length - 1]?.seq_no ?? 0
  const state = await makeClient().resumeRun(runId.value, lastSeq)
  status.value = state.status as RunStatus
  for (const event of state.events) handleEvent(event)
  if (state.pending_approvals.length > 0) pendingApproval.value = state.pending_approvals[0]
}

function newConversation(): void {
  sessionId.value = ''
  runId.value = ''
  events.value = []
  status.value = 'idle'
  pendingApproval.value = null
}
</script>

<template>
  <div class="desktop">
    <header class="topbar">
      <h1 class="app-title">AI 容量指挥官 · 桌面端</h1>
      <div class="topbar-status">
        <el-tag size="small" :type="store.ready ? 'success' : 'danger'">
          {{ store.connection.mode === 'local' ? '本机' : '远端' }} ·
          {{ store.ready ? '就绪' : '未就绪' }}
        </el-tag>
        <el-tag v-if="status !== 'idle'" size="small">{{ status }}</el-tag>
        <el-button size="small" @click="newConversation">新对话</el-button>
        <el-button v-if="runId && !streaming" size="small" @click="recover">恢复状态</el-button>
        <el-button size="small" type="primary" @click="settingsVisible = true">设置</el-button>
      </div>
    </header>

    <p v-if="store.statusError || errorMessage" class="page-error" role="alert">
      {{ store.statusError || errorMessage }}
    </p>

    <main class="stream-area" aria-label="事件流">
      <el-empty v-if="events.length === 0" description="输入指令开始对话" :image-size="80" />
      <EventStreamPanel v-else :events="events" />
    </main>

    <footer class="input-bar">
      <el-input
        v-model="input"
        type="textarea"
        :rows="2"
        :disabled="streaming || !store.ready"
        placeholder="输入指令，回车发送（Shift+回车换行）"
        @keydown.enter.exact.prevent="send"
      />
      <el-button v-if="streaming" type="danger" @click="stop">停止</el-button>
      <el-button v-else type="primary" :disabled="!input.trim() || !store.ready" @click="send">
        发送
      </el-button>
    </footer>

    <ApprovalModal :approval="pendingApproval" @decide="decide" />
    <SettingsDrawer v-model="settingsVisible" />
  </div>
</template>

<style scoped>
.desktop {
  display: flex;
  flex-direction: column;
  height: 100vh;
}

.topbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--space-3) var(--space-4);
  background: var(--color-card);
  border-bottom: 1px solid var(--color-border);
}

.app-title {
  margin: 0;
  font-size: 16px;
}

.topbar-status {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.page-error {
  color: var(--color-destructive);
  padding: 0 var(--space-4);
  margin: var(--space-2) 0 0;
}

.stream-area {
  flex: 1;
  overflow-y: auto;
  padding: var(--space-4);
}

.input-bar {
  display: flex;
  gap: var(--space-2);
  align-items: flex-end;
  padding: var(--space-3) var(--space-4);
  background: var(--color-card);
  border-top: 1px solid var(--color-border);
}
</style>
