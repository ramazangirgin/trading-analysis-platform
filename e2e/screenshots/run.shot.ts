import { expect, test } from '@playwright/test'
import { replayedRun } from './runs'
import { shot } from './support'

const PAGE = { x: 0, y: 0, width: 1440 }

// README, "5. Start an analysis": a finished analysis, its pipeline and the decision card.
test('finished analysis', async ({ page, request }) => {
  const id = await replayedRun(request, 'MU', '2026-09-29')
  await page.goto(`/analyses/${id}`)
  await expect(page.getByText('Completed')).toBeVisible()
  await expect(page.getByRole('heading', { name: 'Portfolio Manager Decision' })).toBeVisible()
  await shot(page, 'run-decision', undefined, { ...PAGE, height: 1000 })
})

// README, "6. Watch it and read the results": the replay is over in seconds, so the run is shown as
// it was a minute in: the event stream is cut after the bull researcher started, and the analysis
// is reported as running.
test('running analysis', async ({ page, request }) => {
  const id = await replayedRun(request, 'NVDA', '2026-09-29')
  const stream = await (await request.get(`/api/analyses/${id}/events`)).text()
  const blocks = stream.split('\n\n')
  const bullStarted = blocks.findIndex(
    (block) => block.includes('Bull Researcher') && block.includes('in_progress'),
  )
  expect(bullStarted).toBeGreaterThan(0)
  const endBlock = 'event: end\ndata: end'
  await page.route(`**/api/analyses/${id}/events`, (route) =>
    route.fulfill({
      contentType: 'text/event-stream',
      // The `end` event keeps the page from showing "Connection lost, reconnecting...".
      body: [...blocks.slice(0, bullStarted + 1), endBlock].join('\n\n') + '\n\n',
    }),
  )
  await page.route(`**/api/analyses/${id}`, async (route) => {
    const response = await route.fetch()
    const analysis = (await response.json()) as Record<string, unknown>
    await route.fulfill({
      response,
      json: { ...analysis, status: 'RUNNING', rating: null, decision: null, finishedAt: null },
    })
  })
  await page.goto(`/analyses/${id}`)
  await expect(page.locator('.n-tag__content', { hasText: 'Running' })).toBeVisible()
  await expect(page.locator('.agent__status', { hasText: 'Running' })).toBeVisible()
  await shot(page, 'run-live', undefined, { ...PAGE, height: 1100 })
})

// User guide, "Watch it and read the results": the tabs of a finished analysis.
test('run tabs', async ({ page, request }) => {
  const id = await replayedRun(request, 'AMD', '2026-09-28')
  await page.goto(`/analyses/${id}`)
  await expect(page.getByText('Completed')).toBeVisible()

  await page.locator('.n-tabs-tab', { hasText: 'Reports' }).click()
  await expect(page.getByText('Market report', { exact: true })).toBeVisible()
  await shot(page, 'run-reports', undefined, { ...PAGE, height: 1000 })

  await page.locator('.n-tabs-tab', { hasText: 'Debates' }).click()
  await expect(page.getByText('Bull Researcher').first()).toBeVisible()
  await shot(page, 'run-debates', undefined, { ...PAGE, height: 1000 })

  await page.locator('.n-tabs-tab', { hasText: 'Stats' }).click()
  await expect(page.getByText('gpt-5.4-mini').first()).toBeVisible()
  await shot(page, 'run-stats', undefined, { ...PAGE, height: 900 })
})

// User guide: a report table that is a series over periods, with the chart beside it. The recording
// has no such table: the run page reads its report from the API, with an empty event stream and the
// fundamentals report replaced by one.
test('table with chart', async ({ page, request }) => {
  const id = await replayedRun(request, 'AMD', '2026-09-27')
  await page.route(`**/api/analyses/${id}/events`, (route) =>
    route.fulfill({ contentType: 'text/event-stream', body: 'event: end\ndata: end\n\n' }),
  )
  await page.route(`**/api/analyses/${id}/report`, async (route) => {
    const response = await route.fetch()
    const report = (await response.json()) as { sections: Record<string, string> }
    const table = [
      '## Quarterly figures',
      '',
      '| Metric | Q3 FY25 | Q4 FY25 | Q1 FY26 | Q2 FY26 | Q3 FY26 | TTM |',
      '|---|---|---|---|---|---|---|',
      '| Gross Margin | 37.7% | 44.7% | 56.0% | 74.4% | **84.6%** | 72.6% |',
      '| Operating Margin | 12.1% | 19.8% | 31.2% | 54.9% | **63.4%** | 48.0% |',
      '| Net Margin | 20.3% | 28.3% | 38.4% | 57.8% | **68.1%** | 55.9% |',
    ].join('\n')
    await route.fulfill({
      response,
      json: { ...report, sections: { ...report.sections, fundamentals_report: table } },
    })
  })
  await page.goto(`/analyses/${id}`)
  await expect(page.getByText('Completed')).toBeVisible()
  await page.locator('.n-tabs-tab', { hasText: 'Reports' }).click()
  await page.getByText('Fundamentals report').click()
  const charted = page.locator('.markdown__charted').first()
  await expect(charted).toBeVisible()
  await expect(charted.locator('canvas, svg').first()).toBeVisible()
  await shot(page, 'run-table-chart', charted)
})

// README, "Reports": the list, the contents and the report with its chart.
test('reports page', async ({ page, request }) => {
  test.setTimeout(240_000)
  await replayedRun(request, 'MU', '2026-09-26')
  await replayedRun(request, 'NVDA', '2026-09-27')
  await page.goto('/reports')
  await page.getByRole('button', { name: /NVDA.*2026-09-27/ }).click()
  await expect(page.getByRole('navigation', { name: 'Contents' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Markdown', exact: true })).toBeVisible()
  await shot(page, 'reports')
})
