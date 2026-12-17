<script setup lang="ts">
import { computed } from 'vue'
import StatusTag from '@/components/common/StatusTag.vue'
import { formatTime } from '@/utils/format'
import type { HealthStatus, ManagedSystem } from '@/types/capacity'

const props = defineProps<{ system: ManagedSystem }>()
const emit = defineEmits<{ open: [number] }>()

const snapshot = computed(() => {
  const raw = (props.system as ManagedSystem & { snapshotMetrics?: { code: string; name: string; extractedValue: string; saturationPct: number; status: HealthStatus | 'missing' }[] }).snapshotMetrics ?? []
  return raw.slice(0, 3)
})
</script>

<template>
  <button type="button" class="app-card card" @click="emit('open', system.id)">
    <div class="head">
      <div>
        <strong>{{ system.name }}</strong>
        <span>{{ system.code }} · {{ system.businessLine || '未设置业务线' }} · {{ system.tier }}</span>
      </div>
      <StatusTag :status="(system.status as HealthStatus)" />
    </div>
    <div class="score">
      <span>{{ system.healthScore }}</span>
      <small>健康分</small>
    </div>
    <ul class="metrics">
      <li v-for="metric in snapshot" :key="metric.code">
        <StatusTag :status="metric.status" />
        <span>{{ metric.name }}</span>
        <span>{{ metric.saturationPct < 0 ? '—' : `${Math.round(metric.saturationPct)}%` }}</span>
      </li>
    </ul>
    <p class="summary">{{ system.bottleneckSummary || '暂无瓶颈摘要' }}</p>
    <small class="time">{{ system.lastAnalyzedAt ? `最近分析 ${formatTime(system.lastAnalyzedAt)}` : '尚未分析' }}</small>
  </button>
</template>

<style scoped>
.card { display: grid; gap: 10px; padding: 14px; text-align: left; cursor: pointer; color: inherit; }
.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 8px; }
.head div { display: grid; gap: 4px; }
.head span { color: var(--app-text-muted); font-size: 12px; }
.score { display: flex; align-items: baseline; gap: 6px; }
.score span { font-size: 30px; font-weight: 800; }
.score small { color: var(--app-text-muted); }
.metrics { list-style: none; margin: 0; padding: 0; display: grid; gap: 4px; }
.metrics li { display: grid; grid-template-columns: 54px 1fr auto; gap: 8px; align-items: center; font-size: 12px; }
.summary { margin: 0; font-size: 12px; line-height: 1.5; color: var(--app-text-muted); }
.time { color: var(--app-text-muted); }
</style>
