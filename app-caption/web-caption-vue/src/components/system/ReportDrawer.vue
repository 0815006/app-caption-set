<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import EvidenceDrawer from '@/components/common/EvidenceDrawer.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import MetricTrendPanel from './MetricTrendPanel.vue'
import { cancelBaseline, exportReport, getReport, setBaseline } from '@/api/analysis'
import { formatTime } from '@/utils/format'
import type { HealthStatus, ReportDetail } from '@/types/capacity'

const props = defineProps<{ reportId: number | null }>()
const visible = ref(false)
const report = ref<ReportDetail | null>(null)
const loading = ref(false)
const error = ref('')
const evidenceVisible = ref(false)
const evidenceTitle = ref('')
const evidence = ref('')
const threshold = ref('')

watch(() => props.reportId, load, { immediate: true })

async function load() {
  if (!props.reportId) {
    visible.value = false
    return
  }
  visible.value = true
  loading.value = true
  error.value = ''
  try {
    report.value = await getReport(props.reportId)
  } catch (ex) {
    error.value = ex instanceof Error ? ex.message : String(ex)
    report.value = null
  } finally {
    loading.value = false
  }
}

function showEvidence(item: { name: string; evidenceNote: string; thresholdRule: string }) {
  evidenceTitle.value = item.name
  evidence.value = item.evidenceNote
  threshold.value = item.thresholdRule
  evidenceVisible.value = true
}

async function download() {
  if (!props.reportId) return
  try {
    const markdown = await exportReport(props.reportId)
    const blob = new Blob([markdown], { type: 'text/markdown;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const anchor = document.createElement('a')
    anchor.href = url
    anchor.download = `capacity-report-${props.reportId}.md`
    anchor.click()
    URL.revokeObjectURL(url)
  } catch (ex) {
    ElMessage.error(ex instanceof Error ? ex.message : '导出失败')
  }
}

async function markBaseline() {
  if (!props.reportId) return
  try {
    await setBaseline(props.reportId)
    ElMessage.success('已设为基线')
    await load()
  } catch (ex) {
    ElMessage.error(ex instanceof Error ? ex.message : '设置基线失败')
  }
}

async function unmarkBaseline() {
  if (!props.reportId) return
  try {
    await cancelBaseline(props.reportId)
    ElMessage.success('已取消基线')
    await load()
  } catch (ex) {
    ElMessage.error(ex instanceof Error ? ex.message : '取消基线失败')
  }
}
</script>

<template>
  <el-drawer v-model="visible" title="体检报告" size="620px">
    <div v-if="loading" class="loading">加载中…</div>
    <div v-else-if="error" class="error">
      <span>{{ error }}</span>
      <el-button size="small" @click="load">重试</el-button>
    </div>
    <template v-else-if="report">
      <div class="summary">
        <strong class="score">{{ report.healthScore }}</strong>
        <StatusTag :status="(report.status as HealthStatus)" />
        <p>{{ report.headlineSummary || '暂无结论' }}</p>
        <span class="meta">{{ formatTime(report.createTime) }}</span>
      </div>
      <el-collapse>
        <el-collapse-item title="Top 瓶颈">
          <p>{{ report.topBottlenecks }}</p>
        </el-collapse-item>
      </el-collapse>
      <h4>指标对照表</h4>
      <el-table :data="report.metricRows" size="small">
        <el-table-column prop="name" label="指标" min-width="120" />
        <el-table-column prop="extractedValue" label="提取值" min-width="100" />
        <el-table-column label="饱和度" width="80">
          <template #default="scope">{{ scope.row.saturationPct < 0 ? '—' : `${Math.round(scope.row.saturationPct)}%` }}</template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="scope"><StatusTag :status="scope.row.status" /></template>
        </el-table-column>
        <el-table-column label="证据" width="70">
          <template #default="scope"><el-button link size="small" @click="showEvidence(scope.row)">查看</el-button></template>
        </el-table-column>
      </el-table>
      <el-collapse class="chunk-meta">
        <el-collapse-item title="切片元数据">
          <pre>{{ report.chunkMeta || '暂无' }}</pre>
        </el-collapse-item>
      </el-collapse>
      <MetricTrendPanel :system-id="report.systemId" :metric-code="report.metricRows[0]?.code" />
    </template>
    <template #footer>
      <el-button v-if="report && !report.isBaseline" type="primary" @click="markBaseline">设为基线</el-button>
      <el-button v-else-if="report?.isBaseline" @click="unmarkBaseline">取消基线</el-button>
      <el-button @click="download">导出 Markdown</el-button>
    </template>
  </el-drawer>
  <EvidenceDrawer v-model="evidenceVisible" :title="evidenceTitle" :evidence="evidence" :threshold="threshold" />
</template>

<style scoped>
.loading, .error { padding: 20px; }
.error { display: flex; gap: 10px; align-items: center; }
.summary { display: grid; gap: 8px; margin-bottom: 16px; }
.summary .score { font-size: 34px; }
.summary p { margin: 0; line-height: 1.6; }
.meta { color: var(--app-text-muted); font-size: 12px; }
h4 { margin: 16px 0 8px; font-size: 14px; }
.chunk-meta { margin-top: 16px; }
pre { white-space: pre-wrap; font-size: 12px; }
</style>
