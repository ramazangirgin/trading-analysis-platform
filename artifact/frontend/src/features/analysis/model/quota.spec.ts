import { describe, expect, it } from 'vitest'
import type { AnalysisQuota, QuotaWindow } from '@/shared/api/types'
import { blockingWindow, quotaLeft, quotaLeftPerWindow } from './quota'

function usage(window: QuotaWindow, used: number, limit: number, resetsAt: string) {
  return { window, used, limit, resetsAt }
}

const DAY_END = '2026-05-07T00:00:00Z'
const WEEK_END = '2026-05-11T00:00:00Z'
const MONTH_END = '2026-06-01T00:00:00Z'

function quota(day: [number, number], week: [number, number], month: [number, number]) {
  return {
    unlimited: false,
    windows: [
      usage('DAY', day[0], day[1], DAY_END),
      usage('WEEK', week[0], week[1], WEEK_END),
      usage('MONTH', month[0], month[1], MONTH_END),
    ],
  } satisfies AnalysisQuota
}

const unlimited: AnalysisQuota = { unlimited: true, windows: [] }

describe('quotaLeftPerWindow', () => {
  it('subtracts the use from the limit per window', () => {
    const left = quotaLeftPerWindow(quota([0, 1], [1, 3], [7, 10]))
    expect(left.map((w) => [w.window, w.left])).toEqual([
      ['DAY', 1],
      ['WEEK', 2],
      ['MONTH', 3],
    ])
  })

  it('never goes below 0 when the limit was lowered under the use', () => {
    expect(quotaLeft(usage('DAY', 5, 2, DAY_END))).toBe(0)
  })

  it('has no windows when unlimited', () => {
    expect(quotaLeftPerWindow(unlimited)).toEqual([])
  })
})

describe('blockingWindow', () => {
  it('is none while every window has credit left', () => {
    expect(blockingWindow(quota([0, 1], [1, 3], [7, 10]))).toBeNull()
  })

  it('is the only full window', () => {
    expect(blockingWindow(quota([1, 1], [1, 3], [7, 10]))?.window).toBe('DAY')
  })

  it('is the full window that resets last when several are full', () => {
    expect(blockingWindow(quota([1, 1], [3, 3], [7, 10]))?.window).toBe('WEEK')
    expect(blockingWindow(quota([1, 1], [3, 3], [10, 10]))?.window).toBe('MONTH')
  })

  it('names a window with limit 0 before one that resets later', () => {
    expect(blockingWindow(quota([0, 0], [3, 3], [10, 10]))?.window).toBe('DAY')
  })

  it('is none when unlimited', () => {
    expect(blockingWindow(unlimited)).toBeNull()
  })
})
