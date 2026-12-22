import { expect, test, type Locator, type Page } from '@playwright/test'
import { completedAnalysis, DECISION_TEXT } from './support'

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
