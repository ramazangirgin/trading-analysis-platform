import type { Role, User } from '@/shared/api/types'

export type LimitsView = { kind: 'unlimited' } | { kind: 'default' | 'own'; text: string }

export function limitsView(user: User, roles: Role[]): LimitsView {
  const unlimited = user.roles.some((userRole) =>
    roles.find((role) => role.id === userRole.id)?.permissions.includes('analysis:unlimited'),
  )
  if (unlimited) return { kind: 'unlimited' }
  const { day, week, month } = user.effectiveAnalysisLimits
  const stored = user.analysisLimits
  const isDefault = stored.day === null && stored.week === null && stored.month === null
  return { kind: isDefault ? 'default' : 'own', text: `${day} / ${week} / ${month}` }
}
