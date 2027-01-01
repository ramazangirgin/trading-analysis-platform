import { describe, expect, it } from 'vitest'
import { chartPalette } from './chartPalette'
import { dark, light, type Palette } from './tokens'

function channel(value: number): number {
  const c = value / 255
  return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4
}

function luminance(hex: string): number {
  const n = parseInt(hex.slice(1, 7), 16)
  return (
    0.2126 * channel((n >> 16) & 255) + 0.7152 * channel((n >> 8) & 255) + 0.0722 * channel(n & 255)
  )
}

function contrast(a: string, b: string): number {
  const la = luminance(a)
  const lb = luminance(b)
  return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05)
}

describe.each([
  ['light', light, chartPalette.light],
  ['dark', dark, chartPalette.dark],
] as [string, Palette, string[]][])('%s chart palette', (_name, palette, series) => {
  it('has eight series colours starting with the accent', () => {
    expect(series).toHaveLength(8)
    expect(series[0]).toBe(palette.accent)
  })

  it('has distinct series colours', () => {
    expect(new Set(series.map((c) => c.toLowerCase())).size).toBe(series.length)
  })

  it.each(series)('%s has contrast of at least 3 on the panel', (colour) => {
    expect(contrast(colour, palette.panel)).toBeGreaterThanOrEqual(3)
  })

  it('does not use the up or down colour', () => {
    expect(series).not.toContain(palette.up)
    expect(series).not.toContain(palette.down)
  })
})
