import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import StatusTag from './StatusTag.vue'

describe('StatusTag', () => {
  it('renders four states', () => {
    for (const status of ['healthy', 'warn', 'crit', 'missing'] as const) {
      const wrapper = mount(StatusTag, { props: { status } })
      expect(wrapper.classes()).toContain(`status-${status}`)
    }
  })
})
