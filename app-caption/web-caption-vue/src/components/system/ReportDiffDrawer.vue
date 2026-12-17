<script setup lang="ts">
import { ref, watch } from 'vue'
import StatusTag from '@/components/common/StatusTag.vue'
import { getReportDiff, listReports } from '@/api/analysis'
import { formatTime } from '@/utils/format'
import type { AnalysisReport, HealthStatus } from '@/types/capacity'

interface DiffRow {
  name: string
  oldValue: string
  newValue: string
  oldStatus: HealthStatus | 'missing'
  newStatus: HealthStatus | 'missing'
}

interface DiffResult {
  healthScoreDelta: number
  rows: DiffRow[]
}

const props = defineProps<{ visible: boolean; report: AnalysisReport | null }>()
const emit = defineEmits<{ 'update:visible': [boolean] }>()
const candidates = ref<AnalysisReport[]>([])
const otherId = ref<number | null>(null)
const diff = ref<DiffResult | null>(null)
const loading = ref(false)

watch(() => props.visible, async (value) => {
  if (!value || !props.report) return
  loading.value = true
  try {
    candidates.value = (await listReports({ systemId: props.report.systemId })).filter((item) => item.id !== props.report!.id)
  } finally {
    loading.value = false
  }
})

async function compare() {
  if (!props.report || !otherId.value) return
  loading.value = true
  try {
    diff.value = (await getReportDiff(props.report.id, otherId.value)) as unknown as DiffResult
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <el-drawer :model-value="visible" title="报告对比" size="600px" @update:model-value="emit('update:visible', $event)">
    <p v-if="loading">加载中…</p>
    <template v-else>
      <el-select v-model="otherId" placeholder="选择旧报告" class="select">
        <el-option v-for="item in candidates" :key="item.id" :label="`${item.title} · ${formatTime(item.createTime)}`" :value="item.id" />
      </el-select>
      <el-button type="primary" :disabled="!otherId" @click="compare">对比</el-button>
    </template>
    <template v-if="diff">
      <p>健康分变化：{{ diff.healthScoreDelta }}</p>
      <el-table :data="diff.rows" size="small">
        <el-table-column prop="name" label="指标" />
        <el-table-column prop="oldValue" label="旧值" />
        <el-table-column prop="newValue" label="新值" />
        <el-table-column label="变化" width="100">
          <template #default="scope"><StatusTag :status="scope.row.newStatus" /></template>
        </el-table-column>
      </el-table>
    </template>
  </el-drawer>
</template>

<style scoped>
.select { width: 100%; margin-bottom: 12px; }
</style>
