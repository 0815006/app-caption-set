<script setup lang="ts">
import { computed } from 'vue'
import type { AgentEvent } from '@/types/agent'

const props = defineProps<{ events: AgentEvent[] }>()

const LABELS: Record<AgentEvent['event_type'], string> = {
  thinking: '思考',
  tool_call: '工具调用',
  tool_result: '工具结果',
  approval: '待审批',
  message: '消息',
  error: '错误',
  done: '完成',
}

const items = computed(() => props.events)

function summary(event: AgentEvent): string {
  const payload = event.payload
  switch (event.event_type) {
    case 'thinking':
    case 'message':
      return String(payload['text'] ?? '')
    case 'tool_call':
      return `${String(payload['tool_name'] ?? '')}(${String(payload['arguments'] ?? '')})`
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
  <ol class="timeline" aria-live="polite">
    <li
      v-for="event in items"
      :key="`${event.run_id}-${event.seq_no}`"
      class="timeline-item"
      :class="`timeline-${event.event_type}`"
    >
      <span class="timeline-tag">{{ LABELS[event.event_type] }}</span>
      <span class="timeline-body">{{ summary(event) }}</span>
    </li>
  </ol>
</template>

<style scoped>
.timeline {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.timeline-item {
  display: flex;
  gap: var(--space-2);
  align-items: flex-start;
  background: var(--color-card);
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  padding: var(--space-2) var(--space-3);
}

.timeline-tag {
  flex-shrink: 0;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-primary);
  background: var(--color-muted);
  border-radius: 4px;
  padding: 2px 6px;
}

.timeline-body {
  white-space: pre-wrap;
  word-break: break-word;
}

.timeline-error .timeline-tag {
  color: var(--color-destructive);
}

.timeline-approval .timeline-tag {
  color: var(--color-accent);
}
</style>
