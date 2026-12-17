import { describe, expect, it } from 'vitest'
import { formatBytes, formatSaturation, formatTime } from './format'

describe('format utils', () => {
  it('formats missing saturation', () => {
    expect(formatSaturation(-1)).toBe('—')
  })

  it('formats zero time as placeholder', () => {
    expect(formatTime(0)).toBe('—')
  })

  it('formats bytes', () => {
    expect(formatBytes(1024)).toBe('1.0 KB')
  })
})
