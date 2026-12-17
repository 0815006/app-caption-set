<script setup lang="ts">
import { useRouter } from 'vue-router'
import type { SpecialEventCountdown } from '@/types/capacity'

defineProps<{ countdowns: SpecialEventCountdown[] }>()
const router = useRouter()

function daysLeft(item: SpecialEventCountdown): number {
  return Math.ceil((item.targetDate - Date.now()) / 86_400_000)
}

function open(item: SpecialEventCountdown) {
  void router.push({ path: '/forecast', query: { tab: 'forecast', systemId: item.systemId, countdownId: item.id, multiplier: item.targetMultiplier } })
}
</script>

<template>
  <section class="app-card panel">
    <h3>倒计时</h3>
    <ul>
      <li v-for="item in countdowns" :key="item.id">
        <button type="button" @click="open(item)">
          <span>{{ item.eventName }}</span>
          <strong>{{ daysLeft(item) }} 天</strong>
        </button>
      </li>
    </ul>
    <p v-if="countdowns.length === 0">暂无倒计时</p>
  </section>
</template>

<style scoped>
.panel { padding: 14px; }
h3 { margin: 0 0 10px; font-size: 14px; }
ul { list-style: none; margin: 0; padding: 0; display: grid; gap: 6px; }
li button { width: 100%; display: flex; justify-content: space-between; background: none; border: 0; border-bottom: 1px solid var(--app-border); padding: 8px 0; cursor: pointer; color: inherit; }
p { color: var(--app-text-muted); font-size: 13px; }
</style>
