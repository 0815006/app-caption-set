<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import AppIcon from '@/components/common/AppIcon.vue'
import { closeTodo } from '@/api/forecast'
import {
  getOverview,
  listActivities,
  type ActivityItem,
  type CockpitOverview,
  type CockpitSystem,
} from '@/api/cockpit'
import type { AlertTodo, SpecialEventCountdown } from '@/types/capacity'

const router = useRouter()
const overview = ref<CockpitOverview | null>(null)
const activities = ref<ActivityItem[]>([])
const loading = ref(true)
const error = ref('')

const systemMap = computed(() => new Map((overview.value?.systems ?? []).map((item) => [item.id, item])))
const kpis = computed(() => {
  const systems = overview.value?.systems ?? []
  return {
    total: systems.length,
    healthy: systems.filter((item) => item.status === 'healthy').length,
    warn: systems.filter((item) => item.status === 'warn').length,
    critical: systems.filter((item) => item.status === 'crit' || item.status === 'missing').length,
    p0: systems.filter((item) => item.tier === 'P0').length,
  }
})

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const [overviewData, activityData] = await Promise.all([getOverview(), listActivities(8)])
    overview.value = overviewData
    activities.value = activityData
  } catch (ex) {
    error.value = ex instanceof Error ? ex.message : String(ex)
  } finally {
    loading.value = false
  }
}

onMounted(load)

function openSystem(id: number): void {
  void router.push(`/systems/${id}`)
}

function openAddSystem(): void {
  void router.push({ path: '/systems', query: { create: '1' } })
}

function openForecast(item: SpecialEventCountdown): void {
  void router.push({
    path: '/forecast',
    query: {
      tab: 'forecast',
      systemId: item.systemId,
      countdownId: item.id,
      multiplier: item.targetMultiplier,
    },
  })
}

function openActivity(item: ActivityItem): void {
  if (item.targetType === 'system' && item.targetId) {
    void router.push(`/systems/${item.targetId}`)
    return
  }
  void router.push('/systems')
}

async function onCloseTodo(item: AlertTodo): Promise<void> {
  try {
    await closeTodo(item.id)
    ElMessage.success('风险待办已处置')
    overview.value = await getOverview()
  } catch (ex) {
    ElMessage.error(ex instanceof Error ? ex.message : '处置失败')
  }
}

function capacityLevel(system: CockpitSystem): number | null {
  const values = (system.snapshotMetrics ?? [])
    .map((metric) => metric.saturationPct)
    .filter((value) => Number.isFinite(value) && value >= 0)
  if (values.length === 0) return null
  return Math.min(100, Math.max(0, Math.max(...values)))
}

function statusLabel(status: string): string {
  if (status === 'healthy') return '健康'
  if (status === 'warn') return '预警'
  if (status === 'crit') return '风险'
  return '待分析'
}

function statusTone(status: string): string {
  if (status === 'healthy') return 'healthy'
  if (status === 'warn') return 'warn'
  return status === 'crit' ? 'crit' : 'missing'
}

function daysLeft(item: SpecialEventCountdown): number {
  return Math.max(0, Math.ceil((item.targetDate - Date.now()) / 86_400_000))
}

function countdownLabel(item: SpecialEventCountdown): string {
  if (item.hasPlaybook) return '已生成预案'
  if (item.status === 'crit') return '待生成预案'
  return '预案待确认'
}

function activityLabel(action: string): string {
  const labels: Record<string, string> = {
    session_create: '创建智能体会话',
    run_stream: '完成智能体诊断',
    run_cancel: '取消分析任务',
    run_approval: '提交人工审批',
    analysis_cancel: '取消文件分析',
    system_create: '接入纳管系统',
    system_update: '更新系统档案',
  }
  return labels[action] ?? action.replaceAll('_', ' ')
}

function activityTone(status: string): string {
  if (['ok', 'success', 'completed', 'healthy'].includes(status)) return 'healthy'
  if (['failed', 'error', 'crit'].includes(status)) return 'crit'
  return 'warn'
}

function shortTime(ms: number): string {
  if (!Number.isFinite(ms) || ms <= 0) return '—'
  return new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(ms))
}

function systemName(id: number): string {
  return systemMap.value.get(id)?.name ?? `系统 #${id}`
}
</script>

<template>
  <section class="cockpit">
    <div v-if="loading" class="loading-grid">
      <div v-for="i in 4" :key="i" class="skeleton kpi-skeleton" />
      <div class="skeleton matrix-skeleton" />
      <div class="skeleton lower-skeleton" />
      <div class="skeleton lower-skeleton" />
    </div>

    <div v-else-if="error" class="error-panel">
      <AppIcon name="alert" :size="28" />
      <strong>指挥舱加载失败</strong>
      <p>{{ error }}</p>
      <button type="button" @click="load">重新加载</button>
    </div>

    <template v-else-if="overview">
      <div class="kpi-grid">
        <article class="kpi-card">
          <span>纳管生产系统总数</span>
          <div class="kpi-value">{{ kpis.total }}</div>
          <small>{{ kpis.p0 }} 个 P0 核心 · {{ Math.max(0, kpis.total - kpis.p0) }} 个 P1/P2</small>
        </article>
        <article class="kpi-card healthy">
          <span>容量健康系统</span>
          <div class="kpi-value">{{ kpis.healthy }}</div>
          <small><AppIcon name="activity" :size="13" /> 运行平稳</small>
        </article>
        <article class="kpi-card warn">
          <span>关注预警系统</span>
          <div class="kpi-value">{{ kpis.warn }}</div>
          <small><AppIcon name="alert" :size="13" /> 存在局部倾斜</small>
        </article>
        <article class="kpi-card crit">
          <span>高危瓶颈系统</span>
          <div class="kpi-value">{{ kpis.critical }}</div>
          <small><AppIcon name="clock" :size="13" /> 需优先介入</small>
        </article>
      </div>

      <section class="panel system-panel">
        <header class="panel-head">
          <div>
            <h2>全行纳管系统容量水位与定制指标矩阵</h2>
            <p>基于各系统最新归档报告与离线日志提取结果生成，点击任意系统进入离线分析工作台</p>
          </div>
          <button class="ghost-button" type="button" @click="openAddSystem">
            <AppIcon name="plus" :size="14" />纳管新系统
          </button>
        </header>

        <div v-if="overview.systems.length === 0" class="empty-state">
          <AppIcon name="server" :size="26" />
          <strong>暂无纳管系统</strong>
          <span>接入首个系统后，这里会展示容量水位与关键指标。</span>
          <button class="primary-button" type="button" @click="openAddSystem">接入系统</button>
        </div>

        <div v-else class="system-list">
          <article v-for="system in overview.systems" :key="system.id" class="system-row">
            <div class="system-info">
              <div class="system-title">
                <h3>{{ system.name }}</h3>
                <span class="status-pill" :class="statusTone(system.status)">
                  <i />{{ statusLabel(system.status) }} · {{ system.healthScore }} 分
                </span>
              </div>
              <div class="system-meta">
                {{ system.code }} · {{ system.tier || '未分级' }} · {{ system.businessLine || '未设置业务线' }} · {{ system.owner || '未指定负责人' }}
              </div>
              <p>{{ system.bottleneckSummary || '暂无瓶颈摘要，等待首次智能诊断。' }}</p>
            </div>

            <div class="capacity-cell">
              <div class="cell-label">综合容量水位</div>
              <template v-if="capacityLevel(system) !== null">
                <div class="capacity-line">
                  <div class="progress-track"><span :class="statusTone(system.status)" :style="{ width: `${capacityLevel(system)}%` }" /></div>
                  <strong>{{ capacityLevel(system) }}%</strong>
                </div>
              </template>
              <div v-else class="no-data">暂无水位数据</div>
              <small>{{ system.lastAnalyzedAt ? `更新于 ${shortTime(system.lastAnalyzedAt)}` : '尚未分析' }}</small>
            </div>

            <div class="metric-grid">
              <div v-for="metric in (system.snapshotMetrics ?? []).slice(0, 3)" :key="metric.code" class="metric-item">
                <span>{{ metric.name }}</span>
                <strong>{{ metric.extractedValue || '—' }}</strong>
                <small :class="statusTone(metric.status)">{{ statusLabel(metric.status) }}</small>
              </div>
              <div v-if="!system.snapshotMetrics?.length" class="metric-empty">暂无关键指标</div>
            </div>

            <button class="row-action" type="button" @click="openSystem(system.id)">
              进入工作台 <AppIcon name="arrowRight" :size="14" />
            </button>
          </article>
        </div>
      </section>

      <div class="lower-grid">
        <div class="left-stack">
          <section class="panel list-panel">
            <header class="panel-head compact">
              <div>
                <h2><AppIcon name="clock" :size="15" />近期特殊保障事项倒计时与预案状态</h2>
              </div>
              <span>点击直达推演工作台</span>
            </header>
            <div v-if="overview.countdowns.length === 0" class="compact-empty">暂无特殊保障倒计时</div>
            <div v-else class="event-list">
              <button v-for="item in overview.countdowns.slice(0, 5)" :key="item.id" class="event-row" type="button" @click="openForecast(item)">
                <span class="countdown-day">T-{{ daysLeft(item) }} 天</span>
                <div class="event-main">
                  <strong>{{ item.eventName }}</strong>
                  <span>{{ systemName(item.systemId) }} · 预测水位 {{ item.predictedSaturationPct ?? 0 }}%</span>
                </div>
                <span class="event-status" :class="item.hasPlaybook ? 'healthy' : 'crit'">{{ countdownLabel(item) }}</span>
                <span class="event-action">查看预案 <AppIcon name="arrowRight" :size="13" /></span>
              </button>
            </div>
          </section>

          <section class="panel list-panel risk-panel">
            <header class="panel-head compact">
              <h2><AppIcon name="alert" :size="15" />风险待办</h2>
              <span>{{ overview.riskTodos.length }} 项待处置</span>
            </header>
            <div v-if="overview.riskTodos.length === 0" class="compact-empty">暂无风险待办</div>
            <div v-else class="risk-list">
              <div v-for="item in overview.riskTodos.slice(0, 4)" :key="item.id" class="risk-row">
                <div><strong>{{ item.ruleName }}</strong><span>{{ item.reason }}</span></div>
                <button type="button" @click="onCloseTodo(item)">处置</button>
              </div>
            </div>
          </section>
        </div>

        <section class="panel list-panel activity-panel">
          <header class="panel-head compact">
            <h2><AppIcon name="archive" :size="15" />近期智能体诊断与基线归档记录</h2>
            <span>共 {{ activities.length }} 条记录</span>
          </header>
          <div v-if="activities.length === 0" class="compact-empty">暂无诊断与归档记录</div>
          <div v-else class="activity-list">
            <button v-for="item in activities.slice(0, 7)" :key="item.id" class="activity-row" type="button" @click="openActivity(item)">
              <time>{{ shortTime(item.time) }}</time>
              <div class="activity-main">
                <span>{{ activityLabel(item.action) }} · {{ item.targetType || 'system' }}</span>
                <strong>{{ item.summary || item.targetId || '查看详情' }}</strong>
              </div>
              <span class="activity-status" :class="activityTone(item.status)">{{ item.status || '完成' }}</span>
            </button>
          </div>
        </section>
      </div>
    </template>
  </section>
</template>

<style scoped>
.cockpit { display: grid; gap: 16px; }
.kpi-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 14px; }
.kpi-card { min-height: 108px; padding: 16px 18px; border: 1px solid var(--app-border); border-radius: 8px; background: var(--app-surface); }
.kpi-card > span { color: var(--app-text-secondary); font-size: 11px; font-weight: 700; }
.kpi-value { margin-top: 8px; color: var(--app-text); font-size: 28px; line-height: 1; font-weight: 800; letter-spacing: -0.03em; }
.kpi-card small { display: flex; align-items: center; gap: 4px; margin-top: 12px; color: var(--app-text-muted); font-size: 10px; }
.kpi-card.healthy .kpi-value, .kpi-card.healthy small { color: var(--app-success); }
.kpi-card.warn .kpi-value, .kpi-card.warn small { color: var(--app-warning); }
.kpi-card.crit .kpi-value, .kpi-card.crit small { color: var(--app-critical); }
.panel { border: 1px solid var(--app-border); border-radius: 8px; background: var(--app-surface); overflow: hidden; }
.panel-head { min-height: 66px; display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 14px 18px; border-bottom: 1px solid var(--app-border); }
.panel-head h2 { margin: 0; display: flex; align-items: center; gap: 7px; color: var(--app-text); font-size: 13px; font-weight: 700; }
.panel-head p { margin: 4px 0 0; color: var(--app-text-muted); font-size: 10px; }
.panel-head.compact { min-height: 48px; padding: 10px 16px; }
.panel-head.compact > span { color: var(--app-text-muted); font-size: 10px; white-space: nowrap; }
.ghost-button, .primary-button { min-height: 30px; display: inline-flex; align-items: center; gap: 6px; border-radius: 5px; padding: 0 10px; font-size: 11px; font-weight: 700; white-space: nowrap; }
.ghost-button { border: 1px solid var(--app-border-strong); background: var(--app-surface-muted); color: var(--app-text-secondary); }
.ghost-button:hover { background: var(--app-surface-hover); color: var(--app-text); }
.primary-button { border: 0; background: var(--app-primary); color: #fff; }
.system-list { display: grid; }
.system-row { min-height: 112px; display: grid; grid-template-columns: minmax(260px, 1.45fr) minmax(160px, .75fr) minmax(260px, 1.15fr) 112px; align-items: center; gap: 20px; padding: 14px 18px; border-bottom: 1px solid var(--app-border); }
.system-row:last-child { border-bottom: 0; }
.system-row:hover { background: color-mix(in srgb, var(--app-surface-hover) 55%, transparent); }
.system-info { min-width: 0; }
.system-title { display: flex; align-items: center; gap: 10px; min-width: 0; }
.system-title h3 { margin: 0; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 13px; }
.status-pill { display: inline-flex; align-items: center; gap: 5px; flex: 0 0 auto; font-size: 10px; font-weight: 700; }
.status-pill i { width: 6px; height: 6px; border-radius: 50%; background: currentColor; }
.healthy { color: var(--app-success); }
.warn { color: var(--app-warning); }
.crit { color: var(--app-critical); }
.missing { color: var(--app-text-muted); }
.system-meta { margin-top: 5px; color: var(--app-text-muted); font-size: 10px; font-family: 'JetBrains Mono', Consolas, monospace; }
.system-info p { margin: 8px 0 0; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; color: var(--app-text-secondary); font-size: 11px; line-height: 1.55; }
.cell-label { margin-bottom: 8px; color: var(--app-text-secondary); font-size: 10px; font-weight: 700; }
.capacity-line { display: flex; align-items: center; gap: 10px; }
.capacity-line strong { width: 38px; text-align: right; font-family: 'JetBrains Mono', Consolas, monospace; font-size: 11px; }
.progress-track { flex: 1; height: 5px; overflow: hidden; border-radius: 99px; background: var(--app-surface-muted); }
.progress-track span { display: block; height: 100%; border-radius: inherit; background: currentColor; }
.capacity-cell small { display: block; margin-top: 7px; color: var(--app-text-muted); font-size: 9px; }
.no-data { color: var(--app-text-muted); font-size: 11px; }
.metric-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px; }
.metric-item { min-width: 0; display: grid; gap: 4px; }
.metric-item span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--app-text-muted); font-size: 9px; }
.metric-item strong { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-family: 'JetBrains Mono', Consolas, monospace; font-size: 12px; }
.metric-item small { font-size: 9px; font-weight: 700; }
.metric-empty { grid-column: 1 / -1; align-self: center; color: var(--app-text-muted); font-size: 11px; }
.row-action { height: 30px; display: inline-flex; align-items: center; justify-content: center; gap: 5px; border: 0; border-radius: 5px; background: var(--app-primary); color: #fff; font-size: 11px; font-weight: 700; }
.row-action:hover { background: var(--app-primary-hover); }
.lower-grid { display: grid; grid-template-columns: minmax(0, 1.15fr) minmax(0, .85fr); gap: 16px; align-items: start; }
.left-stack { display: grid; gap: 16px; }
.event-list, .activity-list { display: grid; }
.event-row { width: 100%; display: grid; grid-template-columns: 64px minmax(0, 1fr) auto 80px; align-items: center; gap: 10px; padding: 11px 16px; border: 0; border-bottom: 1px solid var(--app-border); background: transparent; color: inherit; text-align: left; }
.event-row:last-child, .activity-row:last-child { border-bottom: 0; }
.event-row:hover, .activity-row:hover { background: var(--app-surface-hover); }
.countdown-day { color: var(--app-primary); font-family: 'JetBrains Mono', Consolas, monospace; font-size: 11px; font-weight: 700; }
.event-main, .activity-main { min-width: 0; display: grid; gap: 3px; }
.event-main strong, .activity-main strong { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 11px; }
.event-main span, .activity-main span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--app-text-muted); font-size: 9px; }
.event-status, .activity-status { font-size: 9px; font-weight: 700; white-space: nowrap; }
.event-action { display: inline-flex; align-items: center; justify-content: flex-end; gap: 4px; color: var(--app-text-secondary); font-size: 10px; white-space: nowrap; }
.risk-list { display: grid; }
.risk-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 10px 16px; border-bottom: 1px solid var(--app-border); }
.risk-row:last-child { border-bottom: 0; }
.risk-row div { min-width: 0; display: grid; gap: 3px; }
.risk-row strong { font-size: 11px; }
.risk-row span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--app-text-muted); font-size: 9px; }
.risk-row button { border: 0; background: none; color: var(--app-primary); font-size: 10px; font-weight: 700; }
.activity-row { width: 100%; display: grid; grid-template-columns: 72px minmax(0, 1fr) auto; align-items: center; gap: 10px; padding: 10px 16px; border: 0; border-bottom: 1px solid var(--app-border); background: transparent; color: inherit; text-align: left; }
.activity-row time { color: var(--app-text-muted); font-family: 'JetBrains Mono', Consolas, monospace; font-size: 9px; }
.compact-empty { padding: 20px 16px; color: var(--app-text-muted); font-size: 11px; }
.empty-state { min-height: 260px; display: grid; place-items: center; align-content: center; gap: 8px; color: var(--app-text-muted); }
.empty-state strong { color: var(--app-text); font-size: 13px; }
.empty-state span { font-size: 11px; }
.error-panel { min-height: 360px; display: grid; place-items: center; align-content: center; gap: 8px; border: 1px solid var(--app-border); border-radius: 8px; background: var(--app-surface); color: var(--app-text-muted); }
.error-panel strong { color: var(--app-text); }
.error-panel button { border: 0; background: none; color: var(--app-primary); font-weight: 700; }
.loading-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; }
.skeleton { border: 1px solid var(--app-border); border-radius: 8px; background: linear-gradient(100deg, var(--app-surface) 30%, var(--app-surface-muted) 50%, var(--app-surface) 70%); background-size: 300% 100%; animation: shimmer 1.4s infinite; }
.kpi-skeleton { height: 108px; }
.matrix-skeleton { grid-column: 1 / -1; height: 360px; }
.lower-skeleton { height: 220px; }
@keyframes shimmer { from { background-position: 100% 0; } to { background-position: 0 0; } }

@media (max-width: 1180px) {
  .system-row { grid-template-columns: minmax(240px, 1.2fr) minmax(150px, .7fr) minmax(220px, 1fr); }
  .row-action { grid-column: 1 / -1; justify-self: end; width: 112px; }
}

@media (max-width: 900px) {
  .kpi-grid { grid-template-columns: repeat(2, 1fr); }
  .lower-grid { grid-template-columns: 1fr; }
  .system-row { grid-template-columns: 1fr; gap: 12px; }
  .row-action { grid-column: auto; justify-self: start; }
}

@media (max-width: 600px) {
  .kpi-grid { grid-template-columns: 1fr 1fr; gap: 10px; }
  .kpi-card { min-height: 96px; padding: 13px; }
  .kpi-value { font-size: 24px; }
  .panel-head { align-items: flex-start; flex-direction: column; }
  .panel-head.compact { flex-direction: row; }
  .metric-grid { grid-template-columns: 1fr 1fr; }
  .event-row { grid-template-columns: 56px minmax(0, 1fr); }
  .event-status, .event-action { grid-column: 2; justify-content: flex-start; }
  .activity-row { grid-template-columns: 64px minmax(0, 1fr); }
  .activity-status { grid-column: 2; }
}
</style>
