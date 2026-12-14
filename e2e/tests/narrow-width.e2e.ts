import { expect, test, type Page } from '@playwright/test'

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
