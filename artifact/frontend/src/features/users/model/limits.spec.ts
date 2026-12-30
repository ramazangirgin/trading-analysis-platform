import { describe, expect, it } from 'vitest'
import type { AnalysisLimits, Role, User } from '@/shared/api/types'
import { limitsView } from './limits'

const roles: Role[] = [
  {
    id: 'r-admin',
    name: 'ADMIN',
    builtIn: true,
    description: null,
    permissions: ['analysis:unlimited'],
    userCount: 0,
    version: 0,
  },
  {
    id: 'r-viewer',
    name: 'VIEWER',
    builtIn: true,
    description: null,
    permissions: ['analysis:run'],
    userCount: 0,
    version: 0,
  },
]

function user(roleIds: string[], analysisLimits: AnalysisLimits, effective = [1, 3, 10]): User {
  return {
    id: 'u',
    username: 'u',
    roles: roleIds.map((id) => ({ id, name: id })),
    enabled: true,
    mustChangePassword: false,
    locked: false,
    lockedUntil: null,
    lastLoginAt: null,
    createdAt: '2026-01-01T00:00:00Z',
    updatedAt: '2026-01-01T00:00:00Z',
    analysisLimits,
    effectiveAnalysisLimits: { day: effective[0]!, week: effective[1]!, month: effective[2]! },
    version: 0,
  }
}

describe('limitsView', () => {
  it('shows the platform defaults for a user without limits of their own', () => {
    expect(limitsView(user(['r-viewer'], { day: null, week: null, month: null }), roles)).toEqual({
      kind: 'default',
      text: '1 / 3 / 10',
    })
  })

  it('shows the own limits', () => {
    expect(
      limitsView(user(['r-viewer'], { day: 5, week: 20, month: 50 }, [5, 20, 50]), roles),
    ).toEqual({ kind: 'own', text: '5 / 20 / 50' })
  })

  it('counts a partly own user as own, with the defaults filled in', () => {
    expect(
      limitsView(user(['r-viewer'], { day: 2, week: null, month: null }, [2, 3, 10]), roles),
    ).toEqual({ kind: 'own', text: '2 / 3 / 10' })
  })

  it('shows unlimited for a role with the permission, whatever the stored limits', () => {
    expect(
      limitsView(user(['r-viewer', 'r-admin'], { day: 5, week: 20, month: 50 }), roles),
    ).toEqual({ kind: 'unlimited' })
  })
})
