<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/common/PageHeader.vue'
import SkeletonBlock from '@/components/common/SkeletonBlock.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import StatusTag from '@/components/common/StatusTag.vue'
import SystemEditorDrawer from '@/components/system/SystemEditorDrawer.vue'
import BatchPanel from '@/components/system/BatchPanel.vue'
import FileUploadDialog from '@/components/system/FileUploadDialog.vue'
import FileEditorDrawer from '@/components/system/FileEditorDrawer.vue'
import ReportDrawer from '@/components/system/ReportDrawer.vue'
import ReportDiffDrawer from '@/components/system/ReportDiffDrawer.vue'
import { analyzeFile, cancelAnalysis, getAnalysisStatus, resumeAnalysis } from '@/api/analysis'
import { listReports } from '@/api/analysis'
import type { AnalysisReport, AgentEvent } from '@/types/capacity'
import { useSystemStore } from '@/stores/system'
import type { HealthStatus, ManagedSystem, OpsFileView } from '@/types/capacity'

const route = useRoute()
const router = useRouter()
const store = useSystemStore()
const editorVisible = ref(false)
const editing = ref<ManagedSystem | null>(null)
const uploadVisible = ref(false)
const fileEditorVisible = ref(false)
const activeFile = ref<OpsFileView | null>(null)
const activeReport = ref<AnalysisReport | null>(null)
const reportVisible = ref(false)
const diffVisible = ref(false)
const analyzing = ref<number | null>(null)
const stage = ref('')
const reports = ref<AnalysisReport[]>([])
const runIds = new Map<number, string>()
const aborters = new Map<number, AbortController>()

const keyword = ref('')

onMounted(async () => {
  await store.loadSystems()
  await syncSystemRoute()
  openFromRouteQuery()
})

watch(() => route.params.systemId, syncSystemRoute)
watch(() => [route.query.create, route.query.reportId], openFromRouteQuery)

const routeId = computed(() => Number(route.params.systemId) || null)

async function syncSystemRoute(): Promise<void> {
  const id = Number(route.params.systemId)
  if (!id) {
    store.current = null
    reports.value = []
    return
  }
  await store.selectSystem(id)
  await loadReports(id)
}

function openFromRouteQuery(): void {
  if (route.query.create === '1') openCreate()
  const reportId = Number(route.query.reportId)
  if (reportId) openReport({ id: reportId } as AnalysisReport)
}

async function selectSystem(id: number) {
  await store.selectSystem(id)
  void router.replace(`/systems/${id}`)
  await loadReports(id)
}

async function loadReports(systemId?: number) {
  const id = systemId ?? store.current?.system.id
  if (!id) return
  try { reports.value = await listReports({ systemId: id }) } catch { reports.value = [] }
}

function openCreate() {
  editing.value = null
  editorVisible.value = true
}

function openEdit(item: ManagedSystem) {
  editing.value = item
  editorVisible.value = true
}

async function removeSystem(item: ManagedSystem) {
  await ElMessageBox.confirm(`确认删除系统「${item.name}」？`, '删除确认', { type: 'warning' })
  await store.removeSystem(item.id)
  ElMessage.success('已删除')
}

async function removeFile(item: OpsFileView) {
  await ElMessageBox.confirm(`确认删除文件「${item.fileName}」？原文件将归档。`, '删除确认', { type: 'warning' })
  await store.deleteFile(item.id)
  ElMessage.success('已删除')
}

function editFile(item: OpsFileView) {
  activeFile.value = item
  fileEditorVisible.value = true
}

async function openUploadForBatch(batchId: number): Promise<void> {
  await store.loadFiles(batchId)
  uploadVisible.value = true
}

function openReport(item: AnalysisReport) {
  activeReport.value = item
  reportVisible.value = true
}

async function analyze(item: OpsFileView) {
  analyzing.value = item.id
  stage.value = '连接智能体…'
  const controller = new AbortController()
  aborters.set(item.id, controller)
  try {
    await analyzeFile(item.id, (event: AgentEvent) => {
      stage.value = stageLabel(event.event_type)
      const runId = String(event.run_id ?? '')
      if (runId) runIds.set(item.id, runId)
    }, controller.signal)
    ElMessage.success('分析完成')
    await Promise.all([store.loadFiles(store.selectedBatchId ?? item.id), loadReports()])
  } catch (ex) {
    if (!(ex instanceof DOMException && ex.name === 'AbortError')) ElMessage.error(ex instanceof Error ? ex.message : '分析失败')
  } finally {
    analyzing.value = null
    aborters.delete(item.id)
  }
}

async function cancelAnalyze(item: OpsFileView) {
  aborters.get(item.id)?.abort()
  const runId = runIds.get(item.id)
  if (runId) {
    try { await cancelAnalysis(runId) } catch { /* 流已终止时后端可能已结束 */ }
  }
  await store.loadFiles(item.id)
  analyzing.value = null
}

async function retry(item: OpsFileView) {
  const status = await getAnalysisStatus(item.id)
  if (status.analysisId) {
    openReport({ id: status.analysisId } as AnalysisReport)
    return
  }
  await analyze(item)
}

async function resume(item: OpsFileView) {
  try {
    const outcome = await resumeAnalysis(item.id, 0, (event: AgentEvent) => {
      stage.value = stageLabel(event.event_type)
    })
    if (outcome.archived && outcome.reportId) {
      openReport({ id: outcome.reportId } as AnalysisReport)
    } else {
      ElMessage.info('已恢复事件，等待分析完成')
    }
  } catch (ex) {
    ElMessage.error(ex instanceof Error ? ex.message : '恢复失败')
  } finally {
    await Promise.all([store.loadFiles(store.selectedBatchId ?? item.id), loadReports()])
  }
}
function stageLabel(type: string): string {
  if (type === 'thinking') return '智能体思考中…'
  if (type === 'tool_call') return '正在读取文件…'
  if (type === 'tool_result') return '整理证据…'
  if (type === 'message') return '生成结论…'
  return stage.value
}
</script>

<template>
  <section class="page">
    <template v-if="!routeId">
      <PageHeader title="纳管生产系统中心" description="选择系统进入离线文本投喂与智能诊断工作台，或接入新的纳管系统">
        <el-button type="primary" @click="openCreate">接入系统</el-button>
      </PageHeader>

      <div v-if="store.loading" class="system-grid">
        <div v-for="i in 4" :key="i" class="app-card system-card"><SkeletonBlock height="148px" /></div>
      </div>
      <EmptyState v-else-if="store.error" title="加载失败" :description="store.error" retryable @retry="store.loadSystems(keyword)" />
      <EmptyState v-else-if="store.systems.length === 0" title="暂无纳管系统" description="接入第一个系统后即可维护批次、文件和诊断报告" retryable @retry="store.loadSystems(keyword)" />
      <div v-else class="system-grid">
        <article v-for="item in store.systems" :key="item.id" class="app-card system-card">
          <div class="system-card-head">
            <div>
              <h2>{{ item.name }}</h2>
              <p><span>{{ item.code }}</span><i />{{ item.tier || '未分级' }} 级<i />{{ item.businessLine || '未设置业务线' }}</p>
            </div>
            <StatusTag :status="(item.status as HealthStatus | 'missing')" />
          </div>
          <p class="system-architecture">{{ item.architecture || item.bottleneckSummary || '暂无架构说明，进入工作台后可继续补充系统档案。' }}</p>
          <div class="system-card-foot">
            <div class="system-health">
              <span>容量健康分</span>
              <strong :class="`status-${item.status}`">{{ item.healthScore }}</strong>
              <small>{{ item.owner || '未指定负责人' }}</small>
            </div>
            <div class="system-actions">
              <el-button @click="openEdit(item)">配置指标</el-button>
              <el-button type="primary" @click="selectSystem(item.id)">进入工作台</el-button>
            </div>
          </div>
        </article>
      </div>
    </template>

    <template v-else>
      <PageHeader title="系统分析工作台" description="维护系统档案、维护批次与离线文件投喂">
        <el-button @click="router.push('/systems')">返回系统中心</el-button>
        <el-button type="primary" @click="openCreate">接入系统</el-button>
      </PageHeader>

      <div class="layout">
        <aside class="app-card">
          <el-input v-model="keyword" clearable placeholder="搜索系统" @change="store.loadSystems(keyword)" />
          <div v-if="store.loading" class="list"><SkeletonBlock v-for="i in 3" :key="i" height="44px" /></div>
          <EmptyState v-else-if="store.systems.length === 0" title="暂无系统" description="先接入第一个系统" retryable @retry="store.loadSystems(keyword)" />
          <ul v-else class="list">
            <li v-for="item in store.systems" :key="item.id" :class="{ active: routeId === item.id }">
              <button type="button" @click="selectSystem(item.id)">
                <span class="name">{{ item.name }}</span>
                <StatusTag :status="(item.status as HealthStatus | 'missing')" />
              </button>
              <div class="ops">
                <el-button link size="small" @click="openEdit(item)">编辑</el-button>
                <el-button link size="small" type="danger" @click="removeSystem(item)">删除</el-button>
              </div>
            </li>
          </ul>
        </aside>

        <div class="detail">
          <EmptyState v-if="!store.current" title="请选择系统" description="左侧选择或接入系统后维护批次与文件" />
          <template v-else>
            <div class="app-card head-card">
              <div>
                <h2>{{ store.current.system.name }}</h2>
                <p>{{ store.current.system.code }} · {{ store.current.system.businessLine || '未设置业务线' }}</p>
              </div>
              <StatusTag :status="(store.current.system.status as HealthStatus | 'missing')" />
            </div>

            <BatchPanel @batch-selected="store.loadFiles" @file-requested="openUploadForBatch" />

            <div class="app-card files">
              <div class="file-head">
                <h3>文件列表</h3>
                <el-button type="primary" size="small" :disabled="!store.selectedBatchId" @click="uploadVisible = true">新增文件</el-button>
              </div>
              <EmptyState v-if="store.files.length === 0" title="暂无文件" description="选择批次后新增文件" />
              <el-table v-else :data="store.files" size="small">
                <el-table-column prop="fileName" label="文件名" />
                <el-table-column prop="version" label="版本" width="70" />
                <el-table-column label="状态" width="120">
                  <template #default="scope">
                    <span v-if="analyzing === scope.row.id">{{ stage }}</span>
                    <span v-else>{{ scope.row.status }}</span>
                  </template>
                </el-table-column>
                <el-table-column prop="remark" label="备注" />
                <el-table-column label="操作" width="240">
                  <template #default="scope">
                    <el-button link size="small" @click="editFile(scope.row)">编辑</el-button>
                    <el-button v-if="analyzing === scope.row.id" link size="small" type="warning" @click="cancelAnalyze(scope.row)">取消</el-button>
                    <el-button v-else-if="scope.row.status === 'analyzing'" link size="small" type="primary" @click="resume(scope.row)">恢复</el-button>
                    <el-button v-else-if="scope.row.status === 'archived'" link size="small" type="primary" @click="openReport(reports.find((r) => r.fileId === scope.row.id) ?? { id: scope.row.id } as AnalysisReport)">查看报告</el-button>
                    <el-button v-else-if="scope.row.status === 'error'" link size="small" type="primary" @click="retry(scope.row)">重试</el-button>
                    <el-button v-else link size="small" type="primary" @click="analyze(scope.row)">分析</el-button>
                    <el-button link size="small" type="danger" @click="removeFile(scope.row)">删除</el-button>
                  </template>
                </el-table-column>
              </el-table>

              <div v-if="reports.length" class="reports">
                <h3>历史报告</h3>
                <button v-for="item in reports" :key="item.id" type="button" class="report-row" @click="openReport(item)">
                  <span>{{ item.title }}</span>
                  <span>{{ item.healthScore }} 分</span>
                </button>
              </div>
            </div>
          </template>
        </div>
      </div>
    </template>

    <SystemEditorDrawer v-model:visible="editorVisible" :editing="editing" @saved="store.loadSystems(keyword)" />
    <FileUploadDialog v-model:visible="uploadVisible" :batch-id="store.selectedBatchId" />
    <FileEditorDrawer v-model:visible="fileEditorVisible" :file-id="activeFile?.id ?? null" @saved="store.loadSystems(keyword)" />
    <ReportDrawer :report-id="activeReport?.id ?? null" />
    <ReportDiffDrawer v-model:visible="diffVisible" :report="activeReport" />
  </section>
</template>

<style scoped>
.page { padding: 20px; }
.system-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
.system-card { min-height: 206px; display: flex; flex-direction: column; gap: 14px; padding: 20px; }
.system-card-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; }
.system-card-head h2 { margin: 0; color: var(--app-text); font-size: 16px; }
.system-card-head p { display: flex; flex-wrap: wrap; align-items: center; gap: 7px; margin: 7px 0 0; color: var(--app-text-muted); font-size: 11px; }
.system-card-head p span { color: var(--app-text-secondary); font-family: Consolas, monospace; }
.system-card-head p i { width: 3px; height: 3px; border-radius: 50%; background: var(--app-border-strong); }
.system-architecture { flex: 1; margin: 0; color: var(--app-text-secondary); font-size: 12px; line-height: 1.7; }
.system-card-foot { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding-top: 14px; border-top: 1px solid var(--app-border); }
.system-health { display: grid; grid-template-columns: auto auto; align-items: baseline; gap: 1px 8px; }
.system-health span { color: var(--app-text-muted); font-size: 11px; }
.system-health strong { grid-row: span 2; color: var(--app-text); font-family: Consolas, monospace; font-size: 24px; }
.system-health small { color: var(--app-text-muted); font-size: 11px; }
.system-actions { display: flex; gap: 8px; }
.layout { display: grid; grid-template-columns: 300px 1fr; gap: 16px; align-items: start; }
aside { padding: 14px; }
.list { list-style: none; margin: 12px 0 0; padding: 0; display: grid; gap: 8px; }
.list li { border: 1px solid var(--app-border); border-radius: 10px; padding: 8px 10px; }
.list li.active { border-color: var(--app-primary); }
.list button { width: 100%; display: flex; justify-content: space-between; background: none; border: 0; cursor: pointer; color: inherit; }
.ops { display: flex; justify-content: flex-end; }
.detail { display: grid; gap: 16px; }
.head-card { padding: 16px; display: flex; justify-content: space-between; align-items: center; }
.head-card h2 { margin: 0 0 4px; font-size: 17px; }
.head-card p { margin: 0; color: var(--app-text-muted); font-size: 12px; }
.files { padding: 16px; }
.file-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.file-head h3 { margin: 0; font-size: 14px; }
.reports { margin-top: 16px; }
.reports h3 { margin: 0 0 8px; font-size: 14px; }
.report-row { width: 100%; display: flex; justify-content: space-between; padding: 8px; background: none; border: 0; border-bottom: 1px solid var(--app-border); color: inherit; cursor: pointer; }
@media (max-width: 1100px) { .system-grid { grid-template-columns: 1fr; } }
@media (max-width: 900px) {
  .layout { grid-template-columns: 1fr; }
  .system-card-foot { align-items: flex-start; flex-direction: column; }
}
</style>
