<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { getTokenUsage } from '@/api/config'

const usage = ref<Record<string, unknown> | null>(null)
const loading = ref(false)

onMounted(async () => {
  loading.value = true
  try { usage.value = await getTokenUsage() } finally { loading.value = false }
})
</script>

<template>
  <section class="app-card">
    <h3>Token 用量</h3>
    <pre v-if="usage">{{ usage }}</pre>
    <p v-else-if="loading">加载中…</p>
    <p v-else>暂无数据</p>
  </section>
</template>

<style scoped>
section { padding: 14px; }
h3 { margin: 0 0 10px; font-size: 14px; }
pre { margin: 0; white-space: pre-wrap; font-size: 12px; color: var(--app-text-muted); }
</style>
