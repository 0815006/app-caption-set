<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import BaseChart from '@/components/common/BaseChart.vue'
import { getTrend } from '@/api/analysis'

interface TrendRow {
  recordedAt: number
  saturationPct: number
}

const props = defineProps<{ systemId: number; metricCode?: string }>()
const rows = ref<TrendRow[]>([])
const loading = ref(false)

async function load() {
  if (!props.systemId || !props.metricCode) return
  loading.value = true
  try {
    rows.value = (await getTrend(props.systemId, props.metricCode)) as unknown as TrendRow[]
  } catch {
    rows.value = []
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch(() => props.metricCode, load)

const option = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 40, right: 16, top: 24, bottom: 32 },
  xAxis: { type: 'category', data: rows.value.map((row) => new Date(row.recordedAt).toLocaleDateString()) },
  yAxis: { type: 'value', max: 100 },
  series: [{ name: '饱和度', type: 'line', smooth: true, data: rows.value.map((row) => row.saturationPct) }],
}))
</script>

<template>
  <section class="trend">
    <h4>指标趋势</h4>
    <p v-if="loading">加载中…</p>
    <BaseChart v-else-if="rows.length >= 2" :option="option" height="240px" />
    <p v-else>数据点不足</p>
  </section>
</template>

<style scoped>
.trend { margin-top: 16px; }
h4 { margin: 0 0 8px; font-size: 14px; }
p { color: var(--app-text-muted); font-size: 13px; }
</style>
