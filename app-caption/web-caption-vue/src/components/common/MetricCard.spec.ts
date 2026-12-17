import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import MetricCard from './MetricCard.vue'

describe('MetricCard', () => {
  it('renders at most three metrics and summary', () => {
    const wrapper = mount(MetricCard, {
      props: {
        title: '系统',
        metrics: [1, 2, 3, 4, 5].map((i) => ({
          label: `指标${i}`,
          value: `${i}%`,
          status: 'healthy' as const,
        })),
        summary: '一句话结论',
      },
    })
    expect(wrapper.findAll('.metric')).toHaveLength(3)
    expect(wrapper.text()).toContain('一句话结论')
  })
})
