<script setup lang="ts">
import type { AgentEvent } from '../types/agent'

defineProps<{ events: AgentEvent[] }>()

const LABELS: Record<AgentEvent['event_type'], string> = {
  thinking: '思考',
  tool_call: '工具调用',
  tool_result: '工具结果',
  approval: '待审批',
  message: '消息',
  error: '错误',
  done: '完成',
}

function summary(event: AgentEvent): string {
  const payload = event.payload
  switch (event.event_type) {
    case 'thinking':
    case 'message':
      return String(payload['text'] ?? '')
    case 'tool_call':
      return String(payload['tool_name'] ?? '') + '(' + String(payload['arguments'] ?? '') + ')'
    case 'tool_result':
      return String(payload['output'] ?? '')
    case 'approval':
      return String(payload['summary'] ?? payload['tool_name'] ?? '')
    case 'error':
      return String(payload['message'] ?? '')
    case 'done':
      return String(payload['status'] ?? 'completed')
  }
}
</script>

<template>
  <ol class="stream" aria-live="polite">
    <li
      v-for="event in events"
      :key="event.run_id + '-' + event.seq_no"
      class="stream-item"
      :class="'stream-' + event.event_type"
    >
      <span class="stream-tag">{{ LABELS[event.event_type] }}</span>
      <span class="stream-body">{{ summary(event) }}</span>
    </li>
  </ol>
</template>

<style scoped>
.stream {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.stream-item {
  display: flex;
  gap: var(--space-2);
  align-items: flex-start;
  background: var(--color-card);
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  padding: var(--space-2) var(--space-3);
}

.stream-tag {
  flex-shrink: 0;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-primary);
  background: var(--color-muted);
  border-radius: 4px;
  padding: 2px 6px;
}

.stream-body {
  white-space: pre-wrap;
  word-break: break-word;
}

.stream-error .stream-tag {
  color: var(--color-destructive);
}

.stream-approval .stream-tag {
  color: var(--color-accent);
}
</style>
