<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'

const props = defineProps({
  option: { type: Object as () => Record<string, unknown>, required: true },
  height: { type: String, default: '320px' },
})
const el = ref<HTMLDivElement>()
let chart: echarts.ECharts | null = null

onMounted(() => {
  echarts.use([LineChart, GridComponent, LegendComponent, TooltipComponent, CanvasRenderer])
  chart = echarts.init(el.value)
  chart.setOption(props.option)
})
watch(() => props.option, (option) => chart?.setOption(option, true), { deep: true })
onBeforeUnmount(() => chart?.dispose())
</script>

<template>
  <div ref="el" class="chart" :style="{ height: props.height }" />
</template>

<style scoped>
.chart { width: 100%; }
</style>
