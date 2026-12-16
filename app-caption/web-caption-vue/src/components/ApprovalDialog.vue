<script setup lang="ts">
import { computed, ref } from 'vue'
import type { ApprovalPayload } from '@/types/agent'

const props = defineProps<{ approval: ApprovalPayload | null }>()
const emit = defineEmits<{
  decide: [decision: 'approve' | 'reject', reason: string]
}>()

const reason = ref('')
const visible = computed(() => props.approval !== null)
const argsText = computed(() =>
  props.approval ? JSON.stringify(props.approval.arguments, null, 2) : '',
)

function decide(decision: 'approve' | 'reject'): void {
  emit('decide', decision, reason.value)
  reason.value = ''
}
</script>

<template>
  <el-dialog
    :model-value="visible"
    title="人工审批确认"
    width="480px"
    :close-on-click-modal="false"
    :close-on-press-escape="false"
    :show-close="false"
  >
    <template v-if="approval">
      <p class="approval-summary">{{ approval.summary }}</p>
      <p class="approval-meta">
        工具：<code>{{ approval.tool_name }}</code>
        <el-tag :type="approval.risk_level === 'high' ? 'danger' : 'warning'" size="small">
          {{ approval.risk_level === 'high' ? '高风险' : '中风险' }}
        </el-tag>
      </p>
      <pre class="approval-args">{{ argsText }}</pre>
      <el-input
        v-model="reason"
        type="textarea"
        :rows="2"
        placeholder="拒绝原因（可选，拒绝时回传给模型）"
      />
    </template>
    <template #footer>
      <el-button @click="decide('reject')">拒绝</el-button>
      <el-button type="primary" @click="decide('approve')">批准执行</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.approval-summary {
  margin: 0 0 var(--space-2);
  font-weight: 600;
}

.approval-meta {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin: 0 0 var(--space-2);
}

.approval-args {
  background: var(--color-muted);
  border-radius: var(--radius);
  padding: var(--space-2);
  max-height: 200px;
  overflow: auto;
  font-size: 12px;
}
</style>
