import { describe, expect, it } from 'vitest'

const sources = import.meta.glob('/src/**/*.{vue,ts,css}', {
  query: '?raw',
  import: 'default',
  eager: true,
}) as Record<string, string>

const themeFolder = '/src/shared/theme/'
const colourLiteral = /#[0-9a-fA-F]{3,8}\b|\brgba?\(|\bhsla?\(/
const brandName = /tradingview/i

const files = Object.entries(sources).filter(([path]) => !path.startsWith(themeFolder))

describe('colour literals', () => {
  it('scans the source files', () => {
    expect(files.length).toBeGreaterThan(20)
  })

  it('appear only in shared/theme', () => {
    const offenders = files.filter(([, text]) => colourLiteral.test(text)).map(([path]) => path)
    expect(offenders).toEqual([])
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
