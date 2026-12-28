import { expect, test, type Page } from '@playwright/test'
import { E2E_USER } from './support'

// Runs as the shared admin, whose password and session must not change. The users created here are
// the ones that log in, change their password and get disabled; the tests run in parallel and are
// retried, so each run creates a user with a unique name.

async function logIn(page: Page, username: string, password: string) {
  await page.getByPlaceholder('Username').fill(username)
  await page.getByPlaceholder('Password').fill(password)
  await page.getByRole('button', { name: 'Log in' }).click()
}

test('an admin creates a user who logs in with the one-time password, then disables them', async ({
  page,
  browser,
}) => {
  const username = `e2e-user-${Date.now()}`
  const newPassword = 'a-brand-new-password-1'

  await page.goto('/')
  await page.getByRole('button', { name: 'Admin', exact: true }).click()
  await page.getByText('Users', { exact: true }).click()
  await expect(page).toHaveURL('/admin/users')

  await page.getByRole('button', { name: 'New user' }).click()
  const dialog = page.getByRole('dialog', { name: 'New user' })
  await dialog.getByRole('textbox').first().fill(username)
  await dialog.locator('.n-base-selection').click()
  await page.locator('.n-base-select-option', { hasText: 'VIEWER' }).click()
  await dialog.getByText('New user', { exact: true }).click()
  await dialog.getByRole('button', { name: 'Create' }).click()

  await expect(page.getByText('This password is shown only this once.')).toBeVisible()
  const oneTimePassword = await page.locator('input[readonly]').inputValue()
  expect(oneTimePassword).not.toBe('')
  await page.getByRole('button', { name: 'Done' }).click()

  const row = page.getByRole('row', { name: new RegExp(username) })
  await expect(row).toContainText('VIEWER')
  await expect(row).toContainText('One-time password')

  const context = await browser.newContext({ storageState: { cookies: [], origins: [] } })
  const userPage = await context.newPage()
  try {
    await userPage.goto('/login')
    await logIn(userPage, username, oneTimePassword)
    await expect(userPage).toHaveURL(/\/password\?redirect=\/$/)
    await userPage.getByPlaceholder('Current password').fill(oneTimePassword)
    await userPage.getByPlaceholder('New password', { exact: true }).fill(newPassword)
    await userPage.getByPlaceholder('Repeat new password').fill(newPassword)
    await userPage.getByRole('button', { name: 'Change password' }).click()
    await expect(userPage).toHaveURL('/')
    await expect(userPage.getByRole('button', { name: username })).toBeVisible()
    await expect(userPage.getByRole('button', { name: 'Admin', exact: true })).toHaveCount(0)
    // Load the Analyses page's chunk while the session is valid: the disabled session is refused the
    // asset too, and the 401 that sends the user to the login page is the page's own API call.
    await userPage.getByText('Analyses', { exact: true }).first().click()
    await expect(userPage).toHaveURL('/analyses')
    await userPage.getByText('Dashboard', { exact: true }).click()
    await expect(userPage).toHaveURL('/')

    await page.reload()
    await expect(row).toContainText('Active')
    await expect(row).not.toContainText('One-time password')
    await row.getByRole('button', { name: 'Disable' }).click()
    await page.getByRole('button', { name: 'Confirm' }).click()
    await expect(row).toContainText('Disabled')

    await userPage.getByText('Analyses', { exact: true }).first().click()
    await expect(userPage).toHaveURL(/\/login/)
    await logIn(userPage, username, newPassword)
    await expect(userPage.getByText('Wrong username or password.')).toBeVisible()
  } finally {
    await context.close()
  }
})

test("an admin sets a user's analysis limits, resets them to the default and sees an invalid set refused", async ({
  page,
}) => {
  const username = `e2e-limits-${Date.now()}`

  await page.goto('/admin/users')
  await page.getByRole('button', { name: 'New user' }).click()
  const create = page.getByRole('dialog', { name: 'New user' })
  await create.getByRole('textbox').first().fill(username)
  await create.locator('.n-base-selection').click()
  await page.locator('.n-base-select-option', { hasText: 'VIEWER' }).click()
  await create.getByText('New user', { exact: true }).click()
  await create.getByRole('button', { name: 'Create' }).click()
  await page.getByRole('button', { name: 'Done' }).click()

  const row = page.getByRole('row', { name: new RegExp(username) })
  await expect(row).toContainText('1 / 3 / 10')
  await expect(row).toContainText('Default')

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
  await expect(row).not.toContainText('Default')

  await row.getByRole('button', { name: 'Limits' }).click()
  for (const period of ['day', 'week', 'month']) {
    await dialog.getByRole('switch', { name: `Use the default limit per ${period}` }).click()
  }
  await dialog.getByRole('button', { name: 'Save' }).click()
  await expect(dialog).toBeHidden()
  await expect(row).toContainText('1 / 3 / 10')
  await expect(row).toContainText('Default')

  await row.getByRole('button', { name: 'Limits' }).click()
  await dialog.getByRole('switch', { name: 'Use the default limit per day' }).click()
  await dialog.getByRole('textbox').first().fill('9')
  await dialog.getByRole('button', { name: 'Save' }).click()
  await expect(dialog.getByText('The limits must not fall from day to week to month')).toBeVisible()
  await dialog.getByRole('button', { name: 'Close' }).click()
  await expect(row).toContainText('1 / 3 / 10')
})

test('an admin cannot disable themselves: the button is disabled and says why', async ({
  page,
}) => {
  await page.goto('/admin/users')
  const row = page
    .getByRole('row')
    .filter({ has: page.getByRole('cell', { name: E2E_USER, exact: true }) })
  const disable = row.getByRole('button', { name: 'Disable' })
  await expect(disable).toBeDisabled()

  await disable.locator('..').hover()
  await expect(page.getByText('You cannot disable your own account.')).toBeVisible()
})
