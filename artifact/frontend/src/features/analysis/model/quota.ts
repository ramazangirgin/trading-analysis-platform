import type { AnalysisQuota, QuotaWindowUsage } from '@/shared/api/types'

export type QuotaLeft = QuotaWindowUsage & { left: number }

export function quotaLeft(usage: QuotaWindowUsage): number {
  return Math.max(0, usage.limit - usage.used)
}

export function quotaLeftPerWindow(quota: AnalysisQuota): QuotaLeft[] {
  if (quota.unlimited) return []
  return quota.windows.map((usage) => ({ ...usage, left: quotaLeft(usage) }))
}

/** The full window that stops a start: one with limit 0 first, otherwise the one that resets last. */
export function blockingWindow(quota: AnalysisQuota): QuotaLeft | null {
  const full = quotaLeftPerWindow(quota).filter((usage) => usage.left === 0)
  if (full.length === 0) return null
  const forbidden = full.find((usage) => usage.limit === 0)
  if (forbidden) return forbidden
  return full.reduce((latest, usage) =>
    Date.parse(usage.resetsAt) > Date.parse(latest.resetsAt) ? usage : latest,
  )
}
