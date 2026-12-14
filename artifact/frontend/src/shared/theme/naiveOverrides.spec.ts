import { describe, expect, it } from 'vitest'
import { darkOverrides, lightOverrides } from './naiveOverrides'
import { dark, light } from './tokens'

const naiveDefaults = [
  '#18a058',
  '#2080f0',
  '#d03050',
  '#f0a020',
  '#63e2b7',
  '#70c0e8',
  '#e88080',
  '#f2c97d',
]

describe.each([
  ['light', lightOverrides, light],
  ['dark', darkOverrides, dark],
] as const)('%s overrides', (_name, overrides, palette) => {
  const common = overrides.common ?? {}

  it('take the main colours from the tokens', () => {
    expect(common.primaryColor).toBe(palette.accent)
    expect(common.infoColor).toBe(palette.accent)
    expect(common.successColor).toBe(palette.up)
    expect(common.errorColor).toBe(palette.down)
    expect(common.warningColor).toBe(palette.warn)
  })

  it('leave no Naive UI default colour in the common colours', () => {
    const used = Object.values(common).map((value) => String(value).toLowerCase())
    for (const colour of naiveDefaults) expect(used).not.toContain(colour)
  })

  it('use the panel for cards and the background for the body', () => {
    expect(common.cardColor).toBe(palette.panel)
    expect(common.bodyColor).toBe(palette.bg)
  })
})
