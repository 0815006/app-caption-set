import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import ComparePanel from './ComparePanel.vue'

const system = {
  id: 1, tenantId: 't', name: '订单', code: 'ORDER', businessLine: '', tier: '', owner: '', architecture: '',
  healthScore: 80, status: 'healthy', bottleneckSummary: '', lastAnalyzedAt: null, createTime: 1, updateTime: 1,
}
const periods = [1, 2].map((id) => ({ id, code: `P${id}`, name: `时期${id}`, importance: '', defaultMultiplier: 1, sortOrder: id, enabled: true }))

describe('ComparePanel', () => {
  it('disables run until two periods are selected', async () => {
    const wrapper = mount(ComparePanel, {
      props: { systems: [system], periods },
      global: { stubs: {
        'el-select': { props: ['modelValue'], emits: ['update:modelValue'], template: '<div><slot /></div>' },
        'el-option': true,
        'el-button': { props: ['disabled', 'loading'], template: '<button :disabled="disabled"><slot /></button>' },
        'el-alert': true, 'el-table': true, 'el-table-column': true, 'el-collapse': true, 'el-collapse-item': true,
        EmptyState: { props: ['title'], template: '<div>{{ title }}</div>' },
        StatusTag: true, BaseChart: true,
      } },
    })
    const button = wrapper.find('button')
    expect(button.attributes('disabled')).toBeDefined()
    expect(button.text()).toBe('开始对比')
  })
})
