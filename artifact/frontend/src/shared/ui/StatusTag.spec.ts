import { beforeEach, describe, expect, it, vi } from 'vitest'
import { computed, createSSRApp, h } from 'vue'
import { renderToString } from 'vue/server-renderer'
import { i18n } from '@/shared/i18n'
import type { AnalysisStatus } from '@/shared/api/types'
import { dark, light, type Palette } from '@/shared/theme/tokens'
import StatusTag from './StatusTag.vue'

const preferredDark = vi.hoisted(() => ({ value: false }))
vi.mock('@/shared/theme/useAppPalette', async () => {
  const tokens = await import('@/shared/theme/tokens')
  return {
    useAppPalette: () => ({
      palette: computed(() => (preferredDark.value ? tokens.dark : tokens.light)),
    }),
  }
})

async function render(status: AnalysisStatus) {
  const app = createSSRApp({ render: () => h(StatusTag, { status }) })
  app.use(i18n)
  return (await renderToString(app)).toLowerCase()
}

const tones: [AnalysisStatus, 'up' | 'down' | 'warn' | 'accent'][] = [
  ['RUNNING', 'accent'],
  ['COMPLETED', 'up'],
  ['FAILED', 'down'],
  ['STOPPED', 'warn'],
]

describe('StatusTag', () => {
  beforeEach(() => {
    preferredDark.value = false
  })

  describe.each([
    ['light', light, false],
    ['dark', dark, true],
  ] as [string, Palette, boolean][])('in %s mode', (_name, palette, isDark) => {
    it.each(tones)('colours %s from the %s token', async (status, tone) => {
      preferredDark.value = isDark
      const html = await render(status)
      expect(html).toContain(palette[`${tone}Soft`].toLowerCase())
      expect(html).toContain(palette[`${tone}Text`].toLowerCase())
    })

    it('shows QUEUED in the muted colour', async () => {
      preferredDark.value = isDark
      expect(await render('QUEUED')).toContain(palette.textMuted.toLowerCase())
    })
  })

  it('is not round', async () => {
    expect(await render('RUNNING')).not.toContain('n-tag--round')
  })
})
