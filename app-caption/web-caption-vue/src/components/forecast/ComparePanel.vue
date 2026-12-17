<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import BaseChart from '@/components/common/BaseChart.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import { listBaselines, runCompare } from '@/api/forecast'
import type { AgentEvent, BusinessPeriod, CompareResult, HealthStatus, ManagedSystem } from '@/types/capacity'

interface DegradationSignal {
  component: string
  tpsMultiplier: number
  resourceMultiplier: number
  diagnosis: string
  severity: HealthStatus | 'missing'
}

const props = defineProps<{ systems: ManagedSystem[]; periods: BusinessPeriod[] }>()
const systemId = ref<number | null>(null)
const periodIds = ref<number[]>([])
const running = ref(false)
const stage = ref('')
const error = ref('')
const result = ref<(CompareResult & { degradationSignals?: DegradationSignal[] }) | null>(null)
const trend = ref<Record<string, number>[]>([])

const canRun = computed(() => !!systemId.value && periodIds.value.length >= 2 && periodIds.value.length <= 4 && !running.value)

onMounted(async () => {
  if (!props.systems.length) return
  systemId.value = props.systems[0]!.id
})

const trendOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  legend: { data: trend.value.length ? Object.keys(trend.value[0]!).filter((key) => key !== 'period') : [] },
  grid: { left: 48, right: 16, top: 32, bottom: 32 },
  xAxis: { type: 'category', data: trend.value.map((row) => row.period) },
  yAxis: { type: 'value' },
  series: trend.value.length
    ? Object.keys(trend.value[0]!).filter((key) => key !== 'period').map((key) => ({ name: key, type: 'line', data: trend.value.map((row) => row[key]) }))
    : [],
}))

async function run() {
  if (!systemId.value) return
  running.value = true
  error.value = ''
  result.value = null
  stage.value = '准备基线…'
  try {
    await runCompare({ systemId: systemId.value, periodIds: periodIds.value }, (event: AgentEvent) => {
      if (event.event_type === 'thinking') stage.value = '智能体思考中…'
      if (event.event_type === 'tool_call') stage.value = '读取基线与台账…'
      if (event.event_type === 'message') stage.value = '生成缩放结论…'
      const payload = event.payload as { result?: CompareResult } | undefined
      if (payload?.result) result.value = payload.result
    })
    if (!result.value) {
      const reportId = Number((await listBaselines(systemId.value))[0]?.reportId ?? 0)
      if (reportId) ElMessage.info('对比已归档，结果请在报告中查看')
    }
  } catch (ex) {
    error.value = ex instanceof Error ? ex.message : String(ex)
  } finally {
    running.value = false
  }
}
</script>

<template>
  <section class="app-card compare">
    <div class="form">
      <el-select v-model="systemId" placeholder="选择系统">
        <el-option v-for="item in systems" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
      <el-select v-model="periodIds" multiple placeholder="选择 2～4 个时期">
        <el-option v-for="item in periods" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
      <el-button type="primary" :disabled="!canRun" :loading="running" @click="run">开始对比</el-button>
    </div>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />
    <p v-if="running" class="stage">{{ stage }}</p>
    <EmptyState v-else-if="!result" title="尚未对比" description="选择系统与 2～4 个时期后开始" />

    <template v-else-if="result.degradationSignals?.length || result.scalingConclusion">
      <p class="conclusion">{{ result.scalingConclusion || '已生成缩放结论' }}</p>
      <el-table :data="result.degradationSignals ?? []" size="small">
        <el-table-column prop="component" label="组件" />
        <el-table-column prop="tpsMultiplier" label="TPS 倍率" width="100" />
        <el-table-column prop="resourceMultiplier" label="资源倍率" width="100" />
        <el-table-column prop="diagnosis" label="诊断" />
        <el-table-column label="严重度" width="90">
          <template #default="scope"><StatusTag :status="scope.row.severity" /></template>
        </el-table-column>
      </el-table>
      <el-collapse v-if="trend.length">
        <el-collapse-item title="趋势图"><BaseChart :option="trendOption" /></el-collapse-item>
      </el-collapse>
      <el-collapse v-if="result.markdownReport">
        <el-collapse-item title="Markdown 报告"><pre>{{ result.markdownReport }}</pre></el-collapse-item>
      </el-collapse>
    </template>
  </section>
</template>

<style scoped>
.compare { padding: 16px; }
.form { display: grid; grid-template-columns: 1fr 1fr auto; gap: 12px; align-items: center; margin-bottom: 14px; }
.stage, .conclusion { font-size: 14px; }
.conclusion { font-weight: 600; }
pre { white-space: pre-wrap; font-size: 12px; }
</style>
