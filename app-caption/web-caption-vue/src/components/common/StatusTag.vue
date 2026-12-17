<script setup lang="ts">
import { computed } from 'vue'
import type { HealthStatus } from '@/types/capacity'

const props = defineProps<{ status: HealthStatus | 'missing' }>()
const text = computed(() => ({ healthy: '健康', warn: '预警', crit: '风险', missing: '未检出' })[props.status])
</script>

<template>
  <span class="status-tag" :class="`status-${status}`">{{ text }}</span>
</template>

<style scoped>
.status-tag { font-size: 12px; font-weight: 700; }
.status-healthy { color: var(--app-success); }
.status-warn { color: var(--app-warning); }
.status-crit { color: var(--app-critical); }
.status-missing { color: var(--app-text-muted); }
</style>
