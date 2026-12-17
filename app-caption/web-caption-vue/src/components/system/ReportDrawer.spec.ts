import { mount, flushPromises } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import { nextTick } from 'vue'
import ReportDrawer from './ReportDrawer.vue'

const mockGetReport = vi.fn()
const mockExportReport = vi.fn()

vi.mock('@/api/analysis', () => ({
  getReport: (...args: unknown[]) => mockGetReport(...args),
  exportReport: (...args: unknown[]) => mockExportReport(...args),
  getTrend: vi.fn().mockResolvedValue([]),
}))

const report = {
  id: 1,
  tenantId: 't',
  systemId: 1,
  batchId: 1,
  fileId: 1,
  periodId: 1,
  categoryId: 'c',
  analysisMode: 'SINGLE_FILE',
  title: '报告',
  isBaseline: false,
  healthScore: 82,
  status: 'healthy',
  headlineSummary: '整体健康',
  topBottlenecks: '[]',
  markdownReport: '',
  chunkMeta: '',
  resultJson: '',
  confidence: '',
  assumptions: '',
  fileVersion: 1,
  sessionId: '',
  runId: '',
  createdBy: 1,
  createTime: 1,
  updateTime: 1,
  metricRows: [
    { reportId: 1, code: 'cpu', name: 'CPU', unit: '%', extractedValue: '未在文本中检出', thresholdRule: '>80', saturationPct: -1, status: 'missing', evidenceNote: '无', sortOrder: 0 },
  ],
}

describe('ReportDrawer', () => {
  const tableStub = {
    props: ['data'],
    provide(this: { data?: unknown[] }) { return { rows: this.data ?? [] } },
    template: '<div><slot /></div>',
  }
  const columnStub = {
    inject: ['rows'],
    template: '<div><div v-for="row in rows" :key="row.code"><slot :row="row" /></div></div>',
  }

  it('renders missing metric, evidence on demand and export', async () => {
    mockGetReport.mockResolvedValue(report)
    mockExportReport.mockResolvedValue('# 报告')
    const wrapper = mount(ReportDrawer, {
      props: { reportId: 1 },
      global: { stubs: { 'el-drawer': { template: '<div><slot /><slot name="footer" /></div>' }, 'el-table': tableStub, 'el-table-column': columnStub, 'el-button': { template: '<button @click="$emit(\'click\')"><slot /></button>' }, 'el-collapse': { template: '<div><slot /></div>' }, 'el-collapse-item': { template: '<div><slot /></div>' }, EvidenceDrawer: true, MetricTrendPanel: true } },
    })
    await flushPromises()
    await nextTick()
    expect(wrapper.text()).toContain('未检出')
    expect(wrapper.text()).toContain('查看')
    const exportButton = wrapper.findAll('button').find((button) => button.text() === '导出 Markdown')
    await exportButton!.trigger('click')
    expect(mockExportReport).toHaveBeenCalledWith(1)
  })

  it('shows retry button on load failure', async () => {
    mockGetReport.mockRejectedValue(new Error('加载失败'))
    const wrapper = mount(ReportDrawer, {
      props: { reportId: 2 },
      global: { stubs: { 'el-drawer': { template: '<div><slot /></div>' }, 'el-button': { template: '<button @click="$emit(\'click\')"><slot /></button>' }, 'el-table': true, 'el-table-column': true, 'el-collapse': true, 'el-collapse-item': true, EvidenceDrawer: true, MetricTrendPanel: true, StatusTag: true } },
    })
    await flushPromises()
    expect(wrapper.text()).toContain('重试')
  })
})
