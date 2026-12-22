import { beforeEach, describe, expect, it, vi } from 'vitest'
import { computed, createSSRApp, h } from 'vue'
import { renderToString } from 'vue/server-renderer'
import { i18n } from '@/shared/i18n'
import { dark, light, type Palette } from '@/shared/theme/tokens'
import RatingTag from './RatingTag.vue'

const preferredDark = vi.hoisted(() => ({ value: false }))
vi.mock('@/shared/theme/useAppPalette', async () => {
  const tokens = await import('@/shared/theme/tokens')
  return {
    useAppPalette: () => ({
      palette: computed(() => (preferredDark.value ? tokens.dark : tokens.light)),
    }),
  }
})

async function render(rating: string | null) {
  const app = createSSRApp({ render: () => h(RatingTag, { rating }) })
  app.use(i18n)
  return (await renderToString(app)).toLowerCase()
}

const tones: [string, 'up' | 'down' | 'warn' | 'accent'][] = [
  ['BUY', 'up'],
  ['OVERWEIGHT', 'up'],
  ['HOLD', 'warn'],
  ['UNDERWEIGHT', 'down'],
  ['SELL', 'down'],
  ['REVIEW', 'accent'],
]

describe('RatingTag', () => {
  beforeEach(() => {
    preferredDark.value = false
  })

  describe.each([
    ['light', light, false],
    ['dark', dark, true],
  ] as [string, Palette, boolean][])('in %s mode', (_name, palette, isDark) => {
    it.each(tones)('colours %s from the %s token', async (rating, tone) => {
      preferredDark.value = isDark
      const html = await render(rating)
      expect(html).toContain(palette[`${tone}Soft`].toLowerCase())
      expect(html).toContain(palette[`${tone}Text`].toLowerCase())
    })
  })

  it('accepts upstream spelling', async () => {
    expect(await render('Overweight')).toContain(light.upText.toLowerCase())
  })

  it('shows a dash for an unknown rating', async () => {
    expect(await render('MAYBE')).toContain('—')
    expect(await render(null)).toContain('—')
  })
})
