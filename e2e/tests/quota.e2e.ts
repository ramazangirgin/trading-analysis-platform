import { expect, test, type APIRequestContext } from '@playwright/test'
import { csrfHeaders, loginAsNewUser } from './support'

// The platform starts with the default limits of 1 / 3 / 10, and this test is the only one that
// starts a second run as a non-admin user: every other test starts at most one per user.

async function createAnalyst(admin: APIRequestContext, username: string) {
  const roles = (await (await admin.get('/api/roles')).json()) as { id: string; name: string }[]
  const role = roles.find((candidate) => candidate.name === 'ANALYST')
  expect(role).toBeDefined()
  const created = await admin.post('/api/users', {
    headers: await csrfHeaders(admin),
    data: { username, roleIds: [role!.id] },
  })
  expect(created.ok(), await created.text()).toBe(true)
  return ((await created.json()) as { oneTimePassword: string }).oneTimePassword
}

async function waitPastMidnightUtcWhenNear() {
  const now = Date.now()
  const dayMillis = 24 * 60 * 60 * 1000
  const untilMidnight = dayMillis - (now % dayMillis)
  if (untilMidnight < 2 * 60 * 1000) {
    await new Promise((resolve) => setTimeout(resolve, untilMidnight + 1000))
  }
}

async function waitCompleted(request: APIRequestContext, id: string) {
  await expect
    .poll(
      async () =>
        ((await (await request.get(`/api/analyses/${id}`)).json()) as { status: string }).status,
      { timeout: 45_000 },
    )
    .toBe('COMPLETED')
}

test('an analyst sees what is left, is stopped by the limit and starts again after an admin raises it', async ({
  page,
  request,
  browser,
}) => {
  test.setTimeout(240_000)
  await waitPastMidnightUtcWhenNear()
  const username = `e2e-quota-${Date.now()}`
  const oneTimePassword = await createAnalyst(request, username)
  const { page: analyst, context } = await loginAsNewUser(browser, username, oneTimePassword)
  const startButton = analyst.getByRole('button', { name: 'Start analysis' })
  try {
    await analyst.goto('/analyses/new')
    await expect(analyst.getByText(/This provider needs its key/)).toBeVisible({ timeout: 30_000 })
    await expect(
      analyst.getByText('Analyses left: today 1/1, this week 3/3, this month 10/10'),
    ).toBeVisible()
    await analyst.getByPlaceholder('e.g. NVDA, THYAO.IS, BTC-USD').fill('KO')
    await startButton.click()
    await expect(analyst).toHaveURL(/\/analyses\/(?!new$)[^/]+$/)
    const id = analyst.url().split('/').pop()!
    await waitCompleted(analyst.request, id)

    await analyst.goto('/analyses/new')
    await expect(analyst.getByText(/No analyses left today\. You can start again on/)).toBeVisible({
      timeout: 30_000,
    })
    await expect(startButton).toBeDisabled()

    await analyst.goto(`/analyses/${id}`)
    await analyst.getByRole('button', { name: 'Run again' }).click()
    await expect(
      analyst.getByText(/You have used all analyses allowed .*You can start again on/),
    ).toBeVisible()

    await page.goto('/admin/users')
    const row = page.getByRole('row', { name: new RegExp(username) })
    await expect(row).toContainText('1 / 3 / 10')
    await row.getByRole('button', { name: 'Limits' }).click()
    const dialog = page.locator('.n-card').filter({ hasText: `Analysis limits of ${username}` })
    for (const period of ['day', 'week', 'month']) {
      await dialog.getByRole('switch', { name: `Use the default limit per ${period}` }).click()
    }
    const inputs = dialog.getByRole('textbox')
    await inputs.nth(0).fill('5')
    await inputs.nth(1).fill('20')
    await inputs.nth(2).fill('50')
    await dialog.getByRole('button', { name: 'Save' }).click()
    await expect(dialog).toBeHidden()
    await expect(row).toContainText('5 / 20 / 50')

    await analyst.goto('/analyses/new')
    await expect(
      analyst.getByText('Analyses left: today 4/5, this week 19/20, this month 49/50'),
    ).toBeVisible({ timeout: 30_000 })
    await expect(startButton).toBeEnabled()
    await analyst.getByPlaceholder('e.g. NVDA, THYAO.IS, BTC-USD').fill('KO')
    await startButton.click()
    await expect(analyst).toHaveURL(/\/analyses\/(?!new$)[^/]+$/)
    await waitCompleted(analyst.request, analyst.url().split('/').pop()!)
  } finally {
    await context.close()
  }
})
