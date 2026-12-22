import { defineConfig } from '@playwright/test'
import base from './playwright.config'

// The docs' screenshots (docs/screenshots/), taken the way the end-to-end tests run: the built
// jar, started by start-platform.sh with a throwaway home and ta-runner replaying a recording, in
// the installed Google Chrome. Each screenshots/*.shot.ts sets up what a page needs (over the API)
// and saves it with shot(). `mise run screenshots` builds what they need and takes them all;
// `mise run screenshots compare` only those whose file or title matches.
export default defineConfig({
  ...base,
  testDir: 'screenshots',
  testMatch: '**/*.shot.ts',
  // The base global setup logs in and warms up, and the base storage state keeps the session: the
  // pages show the user menu of `admin`. login.shot.ts uses an empty storage state of its own.
  retries: 0,
  forbidOnly: false,
  reporter: 'list',
  // One at a time: list pages (analyses) must show the same rows on every run.
  workers: 1,
  fullyParallel: false,
  // On the project, not on `use`: the project's device (Desktop Chrome) would override the size.
  projects: (['dark', 'light'] as const).flatMap((colorScheme) =>
    (base.projects ?? []).map((project) => ({
      ...project,
      // shot() writes the light project's images to docs/screenshots/light/.
      name: colorScheme,
      use: {
        ...project.use,
        viewport: { width: 1440, height: 900 },
        deviceScaleFactor: 1,
        colorScheme,
        screenshot: 'off' as const,
        trace: 'off' as const,
      },
    })),
  ),
})
