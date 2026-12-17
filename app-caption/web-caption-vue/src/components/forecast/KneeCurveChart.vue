<script setup lang="ts">
import { computed } from 'vue'
import BaseChart from '@/components/common/BaseChart.vue'

const props = defineProps<{ points?: { multiplier: number; saturationPct: number }[] }>()

const option = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 16, top: 24, bottom: 32 },
  xAxis: { type: 'value', name: '倍率' },
  yAxis: { type: 'value', name: '饱和度', max: 100 },
  series: [{ name: '饱和度', type: 'line', smooth: true, data: (props.points ?? []).map((p) => [p.multiplier, p.saturationPct]) }],
}))
</script>

<template>
  <div>
    <p v-if="!points || points.length < 6" class="placeholder">拐点数据点不足，暂无法绘制曲线</p>
    <BaseChart v-else :option="option" height="260px" />
  </div>
</template>

<style scoped>
.placeholder { color: var(--app-text-muted); font-size: 13px; }
</style>
