import { expect, test, type Locator, type Page } from '@playwright/test'
import { completedAnalysis, csrfHeaders, DECISION_TEXT } from './support'

const WIDTH = 390

test.use({ viewport: { width: WIDTH, height: 844 } })

async function expectNoPageScroll(page: Page) {
  const scrollWidth = await page.evaluate(() => document.documentElement.scrollWidth)
  expect(scrollWidth).toBeLessThanOrEqual(WIDTH)
}

async function expectNavReachable(page: Page) {
  const settings = page.getByRole('navigation').getByRole('link', { name: 'Settings' })
  await settings.scrollIntoViewIfNeeded()
  await settings.click()
  await expect(page).toHaveURL('/settings')
  await expectNoPageScroll(page)
}

const pages: { name: string; path: string; ready: (page: Page) => Locator }[] = [
  { name: 'the dashboard', path: '/', ready: (page) => page.getByText(/Dashboard/).first() },
  {
    name: 'the analyses page',
    path: '/analyses',
    ready: (page) => page.getByRole('columnheader', { name: 'Ticker' }),
  },
  {
    name: 'the new analysis page',
    path: '/analyses/new',
    ready: (page) => page.getByText('Ticker', { exact: true }).first(),
  },
  {
    name: 'the settings page',
    path: '/settings',
    ready: (page) => page.getByText('Presets', { exact: true }).first(),
  },
  {
    name: 'the users page',
    path: '/admin/users',
    ready: (page) => page.getByRole('columnheader', { name: 'Username' }),
  },
  {
    name: 'the roles page',
    path: '/admin/roles',
    ready: (page) => page.getByRole('columnheader', { name: 'Name' }),
  },
  { name: 'the About page', path: '/about', ready: (page) => page.getByText(/About/).first() },
  {
    name: 'the not-found page',
    path: '/no-such-page',
    ready: (page) => page.getByText(/Page not found/).first(),
  },
]

for (const { name, path, ready } of pages) {
  test(`${name} fits a 390px viewport and the nav is reachable`, async ({ page }) => {
    await page.goto(path)
    await expect(page.getByRole('navigation').first()).toBeVisible()
    await expect(ready(page)).toBeVisible()
    await expectNoPageScroll(page)
    await expectNavReachable(page)
  })
}

test('the change-password page fits a 390px viewport', async ({ page }) => {
  await page.goto('/password')
  await expect(page.getByPlaceholder('Current password')).toBeVisible()
  await expectNoPageScroll(page)
  await expectNavReachable(page)
})

test.describe('without a session', () => {
  test.use({ storageState: { cookies: [], origins: [] } })

  test('the login page fits a 390px viewport', async ({ page }) => {
    await page.goto('/login')
    await expect(page.getByPlaceholder('Username')).toBeVisible()
    await expect(page.getByRole('button', { name: 'Log in' })).toBeVisible()
    await expectNoPageScroll(page)
  })

  test('the landing page fits a 390px viewport', async ({ page }) => {
    await page.goto('/')
    await expect(page.getByRole('heading', { name: 'Multi-agent stock analysis' })).toBeVisible()
    await expect(
      page.locator('a[href^="/preview/"]').first().or(page.locator('.empty')),
    ).toBeVisible()
    await expectNoPageScroll(page)
  })
})

test('the preview page of a partial run fits a 390px viewport', async ({ browser, request }) => {
  const id = await completedAnalysis(request, 'NARP')
  const analysis = await request.get(`/api/analyses/${id}`)
  const { version } = (await analysis.json()) as { version: number }
  const changed = await request.put(`/api/analyses/${id}/visibility`, {
    headers: await csrfHeaders(request),
    data: { visibility: 'PARTIAL', version },
  })
  expect(changed.ok(), await changed.text()).toBe(true)

  const context = await browser.newContext({
    viewport: { width: WIDTH, height: 844 },
    storageState: { cookies: [], origins: [] },
  })
  try {
    const page = await context.newPage()
    await page.goto(`/preview/${id}`)
    await expect(page.getByText('Market Analysis')).toBeVisible()
    await expectNoPageScroll(page)
  } finally {
    await context.close()
  }
})

test('a replayed run fits a 390px viewport', async ({ page, request }) => {
  const id = await completedAnalysis(request, 'NARW')
  await page.goto(`/analyses/${id}`)
  await expect(page.getByText(DECISION_TEXT).first()).toBeVisible()
  await expectNoPageScroll(page)
  await expectNavReachable(page)
})

test('the reports page with an opened report fits a 390px viewport', async ({ page, request }) => {
  await completedAnalysis(request, 'NARR')
  await page.goto('/reports')
  await page.locator('.reports__index-select').click()
  await page.locator('.n-base-select-option', { hasText: 'NARR' }).click()
  await expect(page.getByText(DECISION_TEXT).first()).toBeVisible()
  await expectNoPageScroll(page)
  await expectNavReachable(page)
})

test('the compare page fits a 390px viewport', async ({ page, request }) => {
  const first = await completedAnalysis(request, 'NARC')
  const second = await completedAnalysis(request, 'NARD')
  await page.goto(`/analyses/compare?ids=${first},${second}`)
  await expect(page.locator('[data-row="compare.rating"]')).toBeVisible()
  await expectNoPageScroll(page)
  await expectNavReachable(page)
})
