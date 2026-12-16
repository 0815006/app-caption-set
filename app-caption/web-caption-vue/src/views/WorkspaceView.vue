<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import AgentEventTimeline from '@/components/AgentEventTimeline.vue'
import ApprovalDialog from '@/components/ApprovalDialog.vue'
import { useAgentStore } from '@/stores/agent'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()
const agentStore = useAgentStore()
const input = ref('')
const pageError = ref('')

onMounted(async () => {
  try {
    await authStore.loadUser()
    await agentStore.loadSessions()
  } catch (error) {
    pageError.value = error instanceof Error ? error.message : '加载失败'
  }
})

async function handleSend(): Promise<void> {
  const text = input.value.trim()
  if (!text || agentStore.streaming) return
  input.value = ''
  try {
    await agentStore.send(text)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '发送失败')
  }
}

async function handleNewSession(): Promise<void> {
  try {
    await agentStore.newSession()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '创建会话失败')
  }
}

async function handleDecide(decision: 'approve' | 'reject', reason: string): Promise<void> {
  try {
    await agentStore.decide(decision, reason)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '审批提交失败')
  }
}

function handleLogout(): void {
  authStore.logout()
  void router.push({ name: 'login' })
}
</script>

<template>
  <div class="workspace">
    <aside class="sidebar" aria-label="会话列表">
      <div class="sidebar-header">
        <h2 class="sidebar-title">会话</h2>
        <el-button size="small" type="primary" @click="handleNewSession">新建</el-button>
      </div>
      <el-skeleton v-if="agentStore.sessionsLoading" :rows="4" animated />
      <el-empty
        v-else-if="agentStore.sessions.length === 0"
        description="暂无会话，点击新建开始"
        :image-size="60"
      />
      <ul v-else class="session-list">
        <li
          v-for="session in agentStore.sessions"
          :key="session.sessionId"
          class="session-item clickable"
          :class="{ active: session.sessionId === agentStore.currentSessionId }"
          @click="agentStore.selectSession(session.sessionId)"
        >
          {{ session.title || session.sessionId }}
        </li>
      </ul>
    </aside>

    <main class="main-panel">
      <header class="main-header">
        <span class="user-name">{{ authStore.user?.displayName || authStore.user?.username || '' }}</span>
        <div class="header-actions">
          <el-tag v-if="agentStore.status !== 'idle'" size="small">{{ agentStore.status }}</el-tag>
          <el-button
            v-if="agentStore.currentRunId && agentStore.status !== 'running'"
            size="small"
            @click="agentStore.recover()"
          >
            恢复状态
          </el-button>
          <el-button size="small" @click="handleLogout">退出登录</el-button>
        </div>
      </header>

      <p v-if="pageError" class="page-error" role="alert">{{ pageError }}</p>
      <p v-if="agentStore.errorMessage" class="page-error" role="alert">
        {{ agentStore.errorMessage }}
      </p>

      <section class="event-area" aria-label="运行事件流">
        <el-empty
          v-if="agentStore.events.length === 0"
          description="输入消息开始对话"
          :image-size="80"
        />
        <AgentEventTimeline v-else :events="agentStore.events" />
      </section>

      <footer class="input-bar">
        <el-input
          v-model="input"
          type="textarea"
          :rows="2"
          placeholder="输入指令，回车发送（Shift+回车换行）"
          :disabled="agentStore.streaming"
          @keydown.enter.exact.prevent="handleSend"
        />
        <el-button
          v-if="agentStore.streaming"
          type="danger"
          @click="agentStore.stop()"
        >
          停止
        </el-button>
        <el-button
          v-else
          type="primary"
          :disabled="!input.trim()"
          @click="handleSend"
        >
          发送
        </el-button>
      </footer>
    </main>

    <ApprovalDialog :approval="agentStore.pendingApproval" @decide="handleDecide" />
  </div>
</template>

<style scoped>
.workspace {
  display: flex;
  height: 100vh;
}

.sidebar {
  width: 240px;
  flex-shrink: 0;
  border-right: 1px solid var(--color-border);
  background: var(--color-card);
  padding: var(--space-3);
  overflow-y: auto;
}

.sidebar-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--space-3);
}

.sidebar-title {
  margin: 0;
  font-size: 16px;
}

.session-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
}

.session-item {
  padding: var(--space-2);
  border-radius: var(--radius);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: background-color 150ms ease;
}

.session-item:hover {
  background: var(--color-muted);
}

.session-item.active {
  background: var(--color-muted);
  font-weight: 600;
}

.main-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.main-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--space-3) var(--space-4);
  border-bottom: 1px solid var(--color-border);
  background: var(--color-card);
}

.header-actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.user-name {
  font-weight: 600;
}

.page-error {
  color: var(--color-destructive);
  padding: 0 var(--space-4);
  margin: var(--space-2) 0 0;
}

.event-area {
  flex: 1;
  overflow-y: auto;
  padding: var(--space-4);
}

.input-bar {
  display: flex;
  gap: var(--space-2);
  align-items: flex-end;
  padding: var(--space-3) var(--space-4);
  border-top: 1px solid var(--color-border);
  background: var(--color-card);
}

@media (max-width: 768px) {
  .sidebar {
    width: 160px;
  }
}
</style>
