import { useI18n } from 'vue-i18n'
import { ApiError } from '@/shared/api/error'
import type { Analysis, AnalysisErrorCode } from '@/shared/api/types'

/** Upstream agent name ("Market Analyst") -> message key ("market_analyst"). */
export const agentKey = (agent: string): string => agent.toLowerCase().replace(/ /g, '_')

/** Display helpers shared by the pages: translations, locale-aware numbers, dates and durations. */
export function useLabels() {
  const { t, te, d, n, locale } = useI18n()

  const agent = (name: string): string =>
    te(`agents.${agentKey(name)}`) ? t(`agents.${agentKey(name)}`) : name

  /** Upstream language name ("Turkish") in the UI language; custom names are shown as typed. */
  const language = (name: string): string =>
    te(`languages.${name}`) ? t(`languages.${name}`) : name

  const error = (e: unknown): string => {
    if (e instanceof ApiError) {
      if (e.errorCode === 'analysis_quota_exceeded') return quotaError(e)
      return te(`errors.${e.errorCode}`) ? t(`errors.${e.errorCode}`, e.params) : e.message
    }
    return t('errors.unexpected_error')
  }

  const quotaError = (e: ApiError): string => {
    const window = t(`quota.windows.${e.params.window}`)
    const key = Number(e.params.limit) === 0 ? 'analysis_quota_forbidden' : e.errorCode
    return t(`errors.${key}`, {
      ...e.params,
      window,
      resetsAt: dateTime(String(e.params.resetsAt)),
    })
  }

  const errorCode = (code: AnalysisErrorCode | null, fallback: string | null): string =>
    code && te(`errors.${code}`) ? t(`errors.${code}`) : (fallback ?? t('errors.unexpected_error'))

  const dateTime = (iso: string | null): string =>
    iso
      ? new Date(iso).toLocaleString(locale.value, { dateStyle: 'short', timeStyle: 'short' })
      : '—'

  /** When the run started; queued runs have not yet, so their creation time stands in. */
  const startTime = (analysis: Analysis): string =>
    dateTime(analysis.startedAt ?? analysis.createdAt)

  const duration = (ms: number | null): string => {
    if (ms === null || ms <= 0) return '—'
    const seconds = Math.round(ms / 1000)
    const minutes = Math.floor(seconds / 60)
    return minutes > 0
      ? t('common.durationMinutes', { minutes, seconds: seconds % 60 })
      : t('common.durationSeconds', { seconds })
  }

  const integer = (value: number | null | undefined): string =>
    value === null || value === undefined ? '—' : new Intl.NumberFormat(locale.value).format(value)

  const usd = (value: number | null | undefined): string =>
    value === null || value === undefined
      ? '—'
      : new Intl.NumberFormat(locale.value, {
          style: 'currency',
          currency: 'USD',
          maximumFractionDigits: 4,
        }).format(value)

  return { t, d, n, agent, language, error, errorCode, dateTime, startTime, duration, integer, usd }
}
