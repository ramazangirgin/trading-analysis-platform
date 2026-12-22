import { mkdirSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { test, type Locator, type Page } from '@playwright/test'

const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..')

/**
 * Where the docs' screenshots live; SCREENSHOT_DIR writes them elsewhere (to try a shot out). A
 * relative one is taken from the repository root, where the report looks, not from e2e/.
 */
const DIR = resolve(REPO_ROOT, process.env.SCREENSHOT_DIR ?? join('docs', 'screenshots'))

/**
 * Saves the page (or one element of it) as docs/screenshots/<name>.png (docs/screenshots/light/ for
 * the light project), once the page has settled:
 * no requests in flight, fonts loaded, no animation running. A clip (page coordinates) saves that
 * part of the whole page instead.
 */
export async function shot(
  page: Page,
  name: string,
  target?: Locator,
  clip?: { x: number; y: number; width: number; height: number },
) {
  await page.waitForLoadState('networkidle')
  await page.evaluate(() => document.fonts.ready)
  const dir = test.info().project.name === 'light' ? join(DIR, 'light') : DIR
  mkdirSync(dir, { recursive: true })
  const path = join(dir, `${name}.png`)
  const options = { path, animations: 'disabled' as const }
  await (target
    ? target.screenshot(options)
    : page.screenshot({ ...options, clip, fullPage: !!clip }))
  return path
}
