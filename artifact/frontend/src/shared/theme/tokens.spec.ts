import { describe, expect, it } from 'vitest'
import { dark, light, type Palette, type PaletteToken } from './tokens'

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

const textTokens: PaletteToken[] = [
  'text',
  'textMuted',
  'accentText',
  'upText',
  'downText',
  'warnText',
]

const softOf: Record<string, PaletteToken> = {
  accentText: 'accentSoft',
  upText: 'upSoft',
  downText: 'downSoft',
  warnText: 'warnSoft',
}

describe.each([
  ['light', light],
  ['dark', dark],
] as [string, Palette][])('%s palette', (_name, palette) => {
  const cases = textTokens.flatMap((token) =>
    (['bg', 'panel'] as PaletteToken[]).map((background) => [token, background] as const),
  )

  it.each(cases)('%s on %s has contrast of at least 4.5', (token, background) => {
    expect(contrast(palette[token], palette[background])).toBeGreaterThanOrEqual(4.5)
  })

  it.each(Object.entries(softOf))('%s on its tag background is readable', (token, soft) => {
    expect(contrast(palette[token as PaletteToken], palette[soft])).toBeGreaterThanOrEqual(4.5)
  })

  it('textMuted on hover (the QUEUED tag) has contrast of at least 4.5', () => {
    expect(contrast(palette.textMuted, palette.hover)).toBeGreaterThanOrEqual(4.5)
  })
})
