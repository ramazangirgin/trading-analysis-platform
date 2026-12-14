import { describe, expect, it } from 'vitest'

const sources = import.meta.glob('/src/**/*.{vue,ts,css}', {
  query: '?raw',
  import: 'default',
  eager: true,
}) as Record<string, string>

const themeFolder = '/src/shared/theme/'
const colourLiteral = /#[0-9a-fA-F]{3,8}\b|\brgba?\(|\bhsla?\(/
const brandName = /tradingview/i

const allowlist = new Set([
  '/src/shared/charts/useChart.ts',
  '/src/pages/RunDetailPage.vue',
  '/src/pages/ReportsPage.vue',
  '/src/features/analysis/components/CompareTable.vue',
  '/src/features/analysis/components/RunLog.vue',
  '/src/features/reports/components/MarkdownView.vue',
  '/src/features/reports/model/reportDocument.ts',
  '/src/features/preview/components/PreviewCard.vue',
  '/src/features/preview/components/LockedSection.vue',
  '/src/shared/ui/DisclaimerNotice.vue',
])

const files = Object.entries(sources).filter(([path]) => !path.startsWith(themeFolder))

describe('colour literals', () => {
  it('scans the source files', () => {
    expect(files.length).toBeGreaterThan(20)
  })

  it('appear only in shared/theme and the allowlisted files', () => {
    const offenders = files
      .filter(([path, text]) => colourLiteral.test(text) && !allowlist.has(path))
      .map(([path]) => path)
    expect(offenders).toEqual([])
  })

  it('are still present in every allowlisted file', () => {
    const stale = [...allowlist].filter((path) => {
      const text = sources[path]
      return text === undefined || !colourLiteral.test(text)
    })
    expect(stale).toEqual([])
  })
})

describe('brand name', () => {
  it('appears in no source file', () => {
    const offenders = Object.entries(sources)
      .filter(
        ([path, text]) => path !== `${themeFolder}colourLiterals.spec.ts` && brandName.test(text),
      )
      .map(([path]) => path)
    expect(offenders).toEqual([])
  })
})
