import type { AgentEvent } from '@/types/agent'

export type HealthStatus = 'healthy' | 'warn' | 'crit'

export interface ManagedSystem {
  id: number
  tenantId: string
  name: string
  code: string
  businessLine: string
  tier: string
  owner: string
  architecture: string
  healthScore: number
  status: string
  bottleneckSummary: string
  lastAnalyzedAt: number | null
  createTime: number
  updateTime: number
}

export interface MetricDefinition {
  id: number
  code: string
  name: string
  dimension: string
  unit: string
  warnThreshold: string
  critThreshold: string
  weight: number
  isMandatory: boolean
  promptHint: string
  sortOrder: number
  enabled: boolean
}

export interface SystemView {
  system: ManagedSystem
  metrics: MetricDefinition[]
}

export interface BusinessPeriod {
  id: number
  code: string
  name: string
  importance: string
  defaultMultiplier: number
  sortOrder: number
  enabled: boolean
}

export interface FileCategory {
  id: number
  code: string
  name: string
  boundSkillId: number | null
  description: string
  sortOrder: number
  enabled: boolean
}

export interface OpsBatch {
  id: number
  systemId: number
  title: string
  periodId: number | null
  captureWindow: string
  operatorName: string
  remark: string
  createTime: number
  updateTime: number
}

export interface OpsFileView {
  id: number
  fileName: string
  version: number
  status: string
  sizeBytes: number
  checksumSha256: string
  storagePath: string
  remark: string
  categoryId: number | null
  periodId: number | null
  captureWindow: string
}

export interface BatchFilesView {
  files: OpsFileView[]
  archivedCount: number
  totalCount: number
}

export interface ReportMetricRow {
  reportId: number
  code: string
  name: string
  unit: string
  extractedValue: string
  thresholdRule: string
  saturationPct: number
  status: HealthStatus | 'missing'
  evidenceNote: string
  sortOrder: number
}

export interface AnalysisReport {
  id: number
  tenantId: string
  systemId: number
  batchId: number | null
  fileId: number | null
  periodId: number | null
  categoryId: string
  analysisMode: string
  title: string
  isBaseline: boolean
  healthScore: number
  status: string
  headlineSummary: string
  topBottlenecks: string
  markdownReport: string
  chunkMeta: string
  resultJson: string
  confidence: string
  assumptions: string
  fileVersion: number | null
  sessionId: string
  runId: string
  createdBy: number
  createTime: number
  updateTime: number
}

export interface ReportDetail extends AnalysisReport {
  metricRows: ReportMetricRow[]
}

export interface PeriodBaseline {
  id: number
  tenantId: string
  systemId: number
  periodId: number
  reportId: number
  isCurrent: boolean
  createdBy: number
  createTime: number
  updateTime: number
}

export interface SpecialEventCountdown {
  id: number
  systemId: number
  eventName: string
  targetDate: number
  targetMultiplier: number
  predictedSaturationPct: number
  status: string
  hasPlaybook: boolean
  createTime: number
  updateTime: number
}

export interface AlertRule {
  id: number
  name: string
  dayThreshold: number
  saturationThreshold: number
  requireMissingPlaybook: boolean
  enabled: boolean
  sortOrder: number
  createTime: number
  updateTime: number
}

export interface AlertTodo {
  id: number
  systemId: number
  countdownId: number
  ruleName: string
  reason: string
  status: string
  dueDate: number
  closedBy: number | null
  closedAt: number | null
  createTime: number
  updateTime: number
}

export interface ForecastScenario {
  key: 'optimistic' | 'baseline' | 'pessimistic'
  multiplier: number
  predictedOverallScore: number
  predictedStatus: HealthStatus | 'missing'
  firstBreachComponent: string
  peakSaturationPct: number
}

export interface ForecastResult {
  forecastId?: number
  reportId?: number
  predictedOverallScore?: number
  predictedStatus?: HealthStatus | 'missing'
  firstBreachComponent?: string
  scenarios?: ForecastScenario[]
  kneeCurvePoints?: { multiplier: number; saturationPct: number }[]
  confidence?: 'high' | 'medium' | 'low'
  confidenceReason?: string
  assumptions?: string[]
  playbook?: { t7Scale?: string; t0Degrade?: string; redline?: string[]; avalancheSop?: string }
}

export interface CompareResult {
  compareId?: number
  reportId?: number
  scalingConclusion?: string
  degradationSignals?: {
    component: string
    tpsMultiplier: number
    resourceMultiplier: number
    diagnosis: string
    severity: HealthStatus | 'missing'
  }[]
  markdownReport?: string
}

export type { AgentEvent }

