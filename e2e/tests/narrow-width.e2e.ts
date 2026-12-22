import { expect, test, type Page } from '@playwright/test'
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

const pages = [
  { name: 'the dashboard', path: '/', ready: /Dashboard/ },
  { name: 'the analyses page', path: '/analyses', ready: /Analyses/ },
  { name: 'the new analysis page', path: '/analyses/new', ready: /New analysis/ },
  { name: 'the settings page', path: '/settings', ready: /Settings/ },
  { name: 'the users page', path: '/admin/users', ready: /Users/ },
  { name: 'the roles page', path: '/admin/roles', ready: /Roles/ },
  { name: 'the About page', path: '/about', ready: /About/ },
  { name: 'the not-found page', path: '/no-such-page', ready: /Page not found/ },
]

for (const { name, path, ready } of pages) {
  test(`${name} fits a 390px viewport and the nav is reachable`, async ({ page }) => {
    await page.goto(path)
    await expect(page.getByRole('navigation').first()).toBeVisible()
    await expect(page.getByText(ready).first()).toBeVisible()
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

test('the compare page fits a 390px viewport', async ({ page, request }) => {
  const first = await completedAnalysis(request, 'NARC')
  const second = await completedAnalysis(request, 'NARD')
  await page.goto(`/analyses/compare?ids=${first},${second}`)
  await expect(page.locator('[data-row="compare.rating"]')).toBeVisible()
  await expectNoPageScroll(page)
  await expectNavReachable(page)
})
