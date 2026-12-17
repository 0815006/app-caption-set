<script setup lang="ts">
import { formatTime } from '@/utils/format'
import type { ActivityItem } from '@/api/cockpit'

defineProps<{ activities: ActivityItem[] }>()
</script>

<template>
  <section class="app-card feed">
    <h3>活动流</h3>
    <ul>
      <li v-for="item in activities" :key="item.id">
        <span>{{ item.action }}</span>
        <strong>{{ item.summary || item.targetId }}</strong>
        <time>{{ formatTime(item.time) }}</time>
      </li>
    </ul>
    <p v-if="activities.length === 0">暂无活动</p>
  </section>
</template>

<style scoped>
.feed { padding: 14px; }
h3 { margin: 0 0 10px; font-size: 14px; }
ul { list-style: none; margin: 0; padding: 0; display: grid; gap: 8px; }
li { display: grid; grid-template-columns: 120px 1fr auto; gap: 8px; font-size: 12px; }
time { color: var(--app-text-muted); }
p { color: var(--app-text-muted); font-size: 13px; }
</style>
