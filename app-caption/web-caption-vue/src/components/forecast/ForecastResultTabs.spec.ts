import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import ForecastResultTabs from './ForecastResultTabs.vue'
import KneeCurveChart from './KneeCurveChart.vue'

describe('ForecastResultTabs', () => {
  it('renders low-confidence warning and scenario heading', () => {
    const wrapper = mount(ForecastResultTabs, {
      props: {
        result: {
          predictedOverallScore: 78,
          predictedStatus: 'warn',
          confidence: 'low',
          confidenceReason: '基线陈旧',
          scenarios: [
            { key: 'optimistic', multiplier: 0.8, predictedOverallScore: 90, predictedStatus: 'healthy', firstBreachComponent: '', peakSaturationPct: 70 },
            { key: 'baseline', multiplier: 1, predictedOverallScore: 78, predictedStatus: 'warn', firstBreachComponent: '订单服务', peakSaturationPct: 88 },
            { key: 'pessimistic', multiplier: 1.2, predictedOverallScore: 60, predictedStatus: 'crit', firstBreachComponent: '数据库', peakSaturationPct: 96 },
          ],
        },
      },
      global: {
        stubs: {
          'el-tabs': { template: '<div><slot /></div>' },
          'el-tab-pane': { template: '<div><slot /></div>' },
          'el-alert': { props: ['title'], template: '<div>{{ title }}</div>' },
          'el-tag': { template: '<span><slot /></span>' },
          'el-collapse': { template: '<div><slot /></div>' },
          'el-collapse-item': { template: '<div><slot /></div>' },
          StatusTag: true,
          ScenarioTable: true,
          KneeCurveChart: true,
          EmptyState: true,
        },
      },
    })
    expect(wrapper.text()).toContain('基线陈旧')
    expect(wrapper.text()).toContain('三情景对比')
    expect(wrapper.text()).toContain('置信度')
  })
})

describe('KneeCurveChart', () => {
  it('shows placeholder when fewer than six points', () => {
    const wrapper = mount(KneeCurveChart, {
      props: { points: [1, 2, 3].map((multiplier) => ({ multiplier, saturationPct: 50 })) },
      global: { stubs: { BaseChart: true } },
    })
    expect(wrapper.text()).toContain('拐点数据点不足')
  })
})
