import { mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import SystemHealthCard from './SystemHealthCard.vue'
import RiskTodoPanel from './RiskTodoPanel.vue'
import CountdownPanel from './CountdownPanel.vue'

const mockCloseTodo = vi.fn()
vi.mock('@/api/forecast', () => ({ closeTodo: (...args: unknown[]) => mockCloseTodo(...args) }))
const { push } = vi.hoisted(() => ({ push: vi.fn() }))
vi.mock('vue-router', () => ({ useRouter: () => ({ push }) }))

const system = {
  id: 1, tenantId: 't', name: '订单', code: 'ORDER', businessLine: '交易', tier: 'P0', owner: '', architecture: '',
  healthScore: 82, status: 'healthy', bottleneckSummary: '数据库偏高', lastAnalyzedAt: 1, createTime: 1, updateTime: 1,
  snapshotMetrics: [1, 2, 3, 4, 5].map((i) => ({ code: `m${i}`, name: `指标${i}`, extractedValue: 'x', saturationPct: 70, status: 'warn' as const })),
}

describe('Cockpit panels', () => {
  beforeEach(() => vi.clearAllMocks())

  it('renders at most three snapshot metrics', () => {
    const wrapper = mount(SystemHealthCard, {
      props: { system },
      global: { stubs: { StatusTag: true } },
    })
    expect(wrapper.findAll('.metrics li')).toHaveLength(3)
  })

  it('calls close on risk todo disposal', async () => {
    mockCloseTodo.mockResolvedValue(undefined)
    const wrapper = mount(RiskTodoPanel, {
      props: { todos: [{ id: 1, systemId: 1, countdownId: 1, ruleName: '大促临近', reason: '缺少预案', status: 'open', dueDate: 1, closedBy: null, closedAt: null, createTime: 1, updateTime: 1 }] },
      global: { stubs: { 'el-button': { template: '<button @click="$emit(\'click\')"><slot /></button>' } } },
    })
    await wrapper.find('button').trigger('click')
    expect(mockCloseTodo).toHaveBeenCalledWith(1)
  })

  it('navigates with countdown context', async () => {
    const wrapper = mount(CountdownPanel, {
      props: { countdowns: [{ id: 2, systemId: 5, eventName: '大促', targetDate: Date.now() + 1000, targetMultiplier: 1.5, predictedSaturationPct: 90, status: 'warn', hasPlaybook: false, createTime: 1, updateTime: 1 }] },
    })
    await wrapper.find('button').trigger('click')
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ query: expect.objectContaining({ countdownId: 2 }) }))
  })
})
