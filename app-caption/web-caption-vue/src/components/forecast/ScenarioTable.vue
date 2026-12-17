<script setup lang="ts">
import StatusTag from '@/components/common/StatusTag.vue'
import { formatSaturation } from '@/utils/format'
import type { ForecastScenario } from '@/types/capacity'

defineProps<{ scenarios: ForecastScenario[] }>()
</script>

<template>
  <el-table :data="scenarios" size="small">
    <el-table-column label="情景" width="90">
      <template #default="scope">{{ { optimistic: '乐观', baseline: '基准', pessimistic: '悲观' }[scope.row.key as 'optimistic' | 'baseline' | 'pessimistic'] }}</template>
    </el-table-column>
    <el-table-column prop="multiplier" label="倍率" width="80" />
    <el-table-column prop="predictedOverallScore" label="预测分" width="80" />
    <el-table-column label="状态" width="80">
      <template #default="scope"><StatusTag :status="scope.row.predictedStatus" /></template>
    </el-table-column>
    <el-table-column prop="firstBreachComponent" label="首击穿点" />
    <el-table-column label="峰值饱和度" width="110">
      <template #default="scope">{{ formatSaturation(scope.row.peakSaturationPct) }}</template>
    </el-table-column>
  </el-table>
</template>
