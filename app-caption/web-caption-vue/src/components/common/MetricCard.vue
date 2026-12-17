<script setup lang="ts">
import StatusTag from './StatusTag.vue'
import type { HealthStatus } from '@/types/capacity'

export interface MetricItem {
  label: string
  value: string
  status: HealthStatus | 'missing'
}

const props = defineProps({
  title: { type: String, required: true },
  metrics: { type: Array as () => MetricItem[], required: true },
  summary: { type: String, default: '' },
})
</script>

<template>
  <section class="app-card">
    <h3>{{ props.title }}</h3>
    <div class="metrics">
      <div v-for="metric in props.metrics.slice(0, 3)" :key="`${metric.label}-${metric.value}`" class="metric">
        <StatusTag :status="metric.status" />
        <strong>{{ metric.label }}</strong>
        <span>{{ metric.value }}</span>
      </div>
    </div>
    <p v-if="props.summary">{{ props.summary }}</p>
    <slot />
  </section>
</template>

<style scoped>
section { padding: 16px; margin: 0; }
h3 { margin: 0 0 12px; font-size: 15px; }
.metrics { display: grid; gap: 8px; }
.metric { display: grid; grid-template-columns: 54px 1fr auto; gap: 8px; align-items: center; font-size: 13px; }
p { margin: 12px 0 0; color: var(--app-text-muted); font-size: 12px; line-height: 1.5; }
</style>
