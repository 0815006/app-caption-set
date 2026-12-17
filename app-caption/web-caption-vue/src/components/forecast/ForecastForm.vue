<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { listBaselines, listCountdowns, runForecast } from '@/api/forecast'
import type { AgentEvent, BusinessPeriod, ForecastResult, ManagedSystem, PeriodBaseline, SpecialEventCountdown } from '@/types/capacity'

const props = defineProps<{ systems: ManagedSystem[]; periods: BusinessPeriod[]; initialCountdownId?: number | null }>()
const emit = defineEmits<{ complete: [ForecastResult] }>()
const baselines = ref<PeriodBaseline[]>([])
const countdowns = ref<SpecialEventCountdown[]>([])
const running = ref(false)
const stage = ref('')
const error = ref('')
const advanced = ref(false)
const form = reactive({
  systemId: null as number | null,
  baselinePeriodId: null as number | null,
  countdownId: null as number | null,
  eventName: '',
  growthMode: 'OVERALL' as 'OVERALL' | 'QUERY' | 'ACCOUNT' | 'TARGET_TPS',
  growthValue: 1.2,
  targetTps: null as number | null,
  targetConcurrency: null as number | null,
  architectureChange: '',
  scenarioFloatPct: 20,
})

const canRun = computed(() => !!form.systemId && !!form.baselinePeriodId && !running.value
  && (form.growthMode === 'TARGET_TPS' ? !!form.targetTps : !!form.growthValue))

watch(() => props.systems, (value) => {
  if (!form.systemId && value.length) form.systemId = value[0]!.id
}, { immediate: true })

watch(() => form.systemId, async (id) => {
  if (!id) return
  try {
    const [b, c] = await Promise.all([listBaselines(id), listCountdowns(id)])
    baselines.value = b
    countdowns.value = c
    form.baselinePeriodId = b.find((item) => item.isCurrent)?.periodId ?? null
  } catch (ex) {
    error.value = ex instanceof Error ? ex.message : String(ex)
  }
}, { immediate: true })

watch(() => props.initialCountdownId, (id) => {
  if (!id) return
  const item = countdowns.value.find((c) => c.id === id)
  if (item) {
    form.countdownId = item.id
    form.eventName = item.eventName
    form.growthValue = item.targetMultiplier
  }
}, { immediate: true })

async function run() {
  if (!form.systemId || !form.baselinePeriodId) return
  running.value = true
  error.value = ''
  stage.value = '读取基线…'
  const result: ForecastResult = {}
  try {
    await runForecast({
      systemId: form.systemId,
      baselinePeriodId: form.baselinePeriodId,
      countdownId: form.countdownId ?? null,
      eventName: form.eventName || undefined,
      growthMode: form.growthMode,
      growthValue: form.growthMode === 'TARGET_TPS' ? undefined : form.growthValue,
      targetTps: form.targetTps ?? undefined,
      targetConcurrency: form.targetConcurrency ?? undefined,
      architectureChange: form.architectureChange || undefined,
      scenarioFloatPct: form.growthMode === 'TARGET_TPS' ? undefined : form.scenarioFloatPct,
    }, (event: AgentEvent) => {
      if (event.event_type === 'thinking') stage.value = '智能体推演中…'
      if (event.event_type === 'tool_call') stage.value = '读取基线与台账…'
      if (event.event_type === 'message') stage.value = '生成三情景结论…'
      const payload = event.payload as { result?: ForecastResult } | undefined
      if (payload?.result) Object.assign(result, payload.result)
    })
    if (!Object.keys(result).length) {
      ElMessage.info('推演已归档，结果请在历史记录中查看')
      return
    }
    emit('complete', result)
  } catch (ex) {
    error.value = ex instanceof Error ? ex.message : String(ex)
  } finally {
    running.value = false
  }
}
</script>

<template>
  <section class="app-card form-card">
    <h3>推演参数</h3>
    <div class="grid">
      <el-form-item label="系统"><el-select v-model="form.systemId"><el-option v-for="item in systems" :key="item.id" :label="item.name" :value="item.id" /></el-select></el-form-item>
      <el-form-item label="基准时期基线"><el-select v-model="form.baselinePeriodId"><el-option v-for="item in baselines" :key="item.id" :label="`时期 ${item.periodId}${item.isCurrent ? '（当前）' : ''}`" :value="item.periodId" /></el-select></el-form-item>
      <el-form-item label="关联事项"><el-select v-model="form.countdownId" clearable placeholder="可选"><el-option v-for="item in countdowns" :key="item.id" :label="item.eventName" :value="item.id" /></el-select></el-form-item>
      <el-form-item label="增长模式"><el-select v-model="form.growthMode"><el-option label="整体倍率" value="OVERALL" /><el-option label="查询量" value="QUERY" /><el-option label="账号数" value="ACCOUNT" /><el-option label="目标 TPS" value="TARGET_TPS" /></el-select></el-form-item>
      <el-form-item v-if="form.growthMode === 'TARGET_TPS'" label="目标 TPS"><el-input-number v-model="form.targetTps" :min="0.1" /></el-form-item>
      <el-form-item v-else label="增长倍率"><el-input-number v-model="form.growthValue" :min="0.1" :step="0.1" /></el-form-item>
    </div>
    <el-collapse v-model="advanced">
      <el-collapse-item title="高级设置" name="advanced">
        <el-form-item label="架构变更"><el-input v-model="form.architectureChange" type="textarea" /></el-form-item>
        <el-form-item label="情景浮动（%）"><el-input-number v-model="form.scenarioFloatPct" :min="1" :max="80" /></el-form-item>
        <el-form-item label="目标并发"><el-input-number v-model="form.targetConcurrency" :min="1" /></el-form-item>
      </el-collapse-item>
    </el-collapse>
    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />
    <div class="actions">
      <span v-if="running" class="stage">{{ stage }}</span>
      <el-button type="primary" :disabled="!canRun" :loading="running" @click="run">开始推演</el-button>
    </div>
  </section>
</template>

<style scoped>
.form-card { padding: 16px; }
h3 { margin: 0 0 12px; font-size: 14px; }
.grid { display: grid; grid-template-columns: 1fr 1fr; gap: 0 16px; }
.actions { display: flex; justify-content: flex-end; align-items: center; gap: 12px; }
.stage { font-size: 13px; color: var(--app-text-muted); }
@media (max-width: 768px) { .grid { grid-template-columns: 1fr; } }
</style>
