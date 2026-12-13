# Plan: Theme tokens, Naive UI overrides and the app shell

- **Issue**: #193 (UI style modelled on TradingView instead of Naive UI defaults)
- **Plan**: 1 of 4 for this issue; depends on: none
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

The app gets its own trading-style look in light and dark: one theme module holds every colour,
Naive UI is configured from it (no default Naive blue or green left), cards become flat panels and
tables dense through the theme, and the header becomes a compact toolbar with an accent underline on
the active item. Ratings and run statuses use the up / down / accent colours. Every docs screenshot
is retaken, in dark and, new, in light. Later plans restyle the pages' own parts
(`193-data-pages-and-tables`, `193-charts-and-reports`, `193-login-and-public-pages`).

## Affected parts and their conventions

- Frontend (`artifact/frontend/src`): [frontend-folder-structure.md](../docs/coding-convention/frontend-folder-structure.md),
  [repository-code-comments.md](../docs/coding-convention/repository-code-comments.md),
  [repository-dependency-hygiene.md](../docs/coding-convention/repository-dependency-hygiene.md).
- End-to-end tests and screenshots (`e2e/`): [agentic-development.md, "Documentation and screenshots"](../docs/agentic-development.md#documentation-and-screenshots).

## Design

- **New shared segment `src/shared/theme/`** (no feature knowledge, so `shared`; the ESLint
  `shared/*` element already covers it). It is the only place in `src/` with colour literals.
  - `tokens.ts`: `light` and `dark` palettes with the issue's values: `bg`, `panel`, `border`, `text`,
    `textMuted`, `accent`, `up`, `down`, `warn` (amber, for HOLD and warnings: `#FF9800` family),
    plus `accentSoft` / `warnSoft` / `hover` tints for highlights and row hover. Where a base colour
    fails WCAG AA as text on its background (the light `up` `#089981` and `down` `#F23645` on white,
    the dark muted grey on `#131722`), the palette adds a darker or lighter `*Text` variant used for
    text and tag labels; fills and chart lines keep the base colour. `fontFamily` is the issue's
    system stack, `fontSizeBase` 13px.
  - `naiveOverrides.ts`: `GlobalThemeOverrides` per mode built from the tokens: `common` (primary,
    info, success = up, error = down, warning = warn and their hover/pressed shades, body, card,
    modal, popover and table colours, border, divider, text colours, font, radius 4px),
    `Card` (1px border, 4px radius, smaller padding, small title), `DataTable` (dense paddings,
    muted small header, row hover from `hover`), `Tag` (radius 2px), `Layout` (header and body
    colours), `Button`, `Input`, `Dropdown`.
  - `useAppTheme.ts`: follows `usePreferredDark()` as `App.vue` does today and returns the Naive
    theme, the overrides and the current palette; it writes every token as a CSS custom property
    `--app-<token>` (e.g. `--app-up`) on `document.documentElement` and sets `color-scheme`, so
    scoped styles and teleported popovers use `var(--app-…)` instead of literals.
  - `global.css`, imported once by `main.ts`: body background and text, font stack,
    `font-variant-numeric: tabular-nums` on tables and a `.num` class (right-aligned number cell),
    Naive card titles in small muted uppercase (`.n-card-header__main`).
- **No colour literal outside `shared/theme`**: a Vitest spec in the theme folder reads every
  `src/**/*.{vue,ts,css}` with `import.meta.glob(..., { query: '?raw', eager: true })` (no Node
  types needed in `tsconfig.json`) and fails on a hex, `rgb(…)` or `hsl(…)` literal outside
  `shared/theme`, and on the text "TradingView" anywhere (the issue's no-brand rule). Files the later
  plans restyle are on an explicit allowlist in the spec: `shared/charts/useChart.ts`,
  `pages/RunDetailPage.vue`, `pages/ReportsPage.vue`, `features/analysis/components/CompareTable.vue`,
  `features/analysis/components/RunLog.vue`, `features/reports/components/MarkdownView.vue`,
  `features/reports/model/reportDocument.ts`, `features/preview/components/PreviewCard.vue`,
  `features/preview/components/LockedSection.vue`; each later plan removes its entries, the last
  one the allowlist itself.
- **Header** (`App.vue`): about 48px, panel background, 1px bottom border; the active nav item and
  the active Admin button get the accent colour and a 2px accent underline instead of opacity and
  bold. At 390px the nav row scrolls horizontally inside itself (no page scroll); the disclaimer
  stays below it.
- **Tags**: `RatingTag` passes NTag's `color` (`color`, `textColor`, `borderColor`) from the palette:
  BUY / OVERWEIGHT up, SELL / UNDERWEIGHT down, HOLD warn, REVIEW accent; `StatusTag` drops `round`,
  RUNNING accent, COMPLETED up, FAILED down, STOPPED warn, QUEUED muted.
- **Screenshots in both themes**: the screenshots config gets a second project, `light`
  (`colorScheme: 'light'`), next to the dark one; `shot()` writes the light project's images to
  `docs/screenshots/light/<name>.png` (from `test.info().project.name`), the dark ones stay in
  `docs/screenshots/`. `mise run screenshots [filter]` takes both, and its report runs over both
  folders. The docs keep showing the dark images except the new "Appearance" section.
- The four screenshots that were taken by hand (`run-reports`, `run-debates`, `run-stats`,
  `run-table-chart`) get `*.shot.ts` tests in `run.shot.ts`, from a replayed run (the tabs of the
  run detail page; for the table chart, the fundamentals report section, stubbing the report with
  `page.route` like `run-live` does if the recording has no series table).

## Work packages

### WP1: Theme module

- **Status**: open
- **Depends on**: none
- **Files**: `artifact/frontend/src/shared/theme/tokens.ts`, `tokens.spec.ts`, `naiveOverrides.ts`,
  `naiveOverrides.spec.ts`, `useAppTheme.ts`, `global.css` (all in `src/shared/theme/`)
- **Tests**: `tokens.spec.ts` computes the WCAG contrast ratio of every text / background pair
  (text, muted, every `*Text` and tag label on `bg` and `panel`) in both palettes and expects ≥ 4.5;
  `naiveOverrides.spec.ts` checks that primary, info, success, error and warning come from the
  tokens in both modes and none equals Naive UI's default (`#18a058`, `#2080f0`, `#d03050`,
  `#f0a020` and their dark-theme counterparts).

### WP2: Colour-literal and brand guard

- **Status**: open
- **Depends on**: none
- **Files**: `artifact/frontend/src/shared/theme/colourLiterals.spec.ts`
- **Tests**: the spec itself; prove once by hand that it fails on a literal added to a file not on
  the allowlist, and on an allowlisted file that no longer has one (so stale entries are removed).

### WP3: App shell and header

- **Status**: open
- **Depends on**: WP1
- **Files**: `artifact/frontend/src/app/App.vue`, `src/app/main.ts`, `src/shared/ui/DisclaimerNotice.vue`,
  `src/shared/ui/LocaleSwitcher.vue`, `src/features/auth/components/UserMenu.vue`
- **Steps**:
  - [ ] `App.vue` takes theme and overrides from `useAppTheme()`; header, nav, admin dropdown
        button, footer and content padding as in "Design".
  - [ ] `DisclaimerNotice`, `LocaleSwitcher`, `UserMenu`: their literals and opacity tricks replaced
        by `var(--app-…)`, sized for the 48px bar.
- **Tests**: `DisclaimerNotice.spec.ts` still passes; the colour-literal guard passes for these
  files.

### WP4: Rating and status tags

- **Status**: open
- **Depends on**: WP1
- **Files**: `artifact/frontend/src/shared/ui/RatingTag.vue`, `RatingTag.spec.ts`, `StatusTag.vue`,
  `StatusTag.spec.ts` (all in `src/shared/ui/`)
- **Tests**: SSR render (as `DisclaimerNotice.spec.ts` does) in both modes: each rating and status
  gets the token colour of "Design", the status tag is not round, an unknown rating still renders
  `—`.

### WP5: Screenshots in both themes

- **Status**: open
- **Depends on**: none
- **Files**: `e2e/playwright.screenshots.config.ts`, `e2e/screenshots/support.ts`,
  `e2e/screenshots/run.shot.ts`, `mise.toml`
- **Tests**: `mise run screenshots run-` writes the run images into both folders and its report
  lists both.

### WP6: Narrow-width check

- **Status**: open
- **Depends on**: WP3
- **Files**: `e2e/tests/narrow-width.e2e.ts`
- **Tests**: at a 390×844 viewport, for the dashboard, the About page and the not-found page,
  `document.documentElement.scrollWidth` is at most 390 and the nav is reachable; the later plans
  add their pages to the same file.

## Tests

The issue's criteria this plan proves: WCAG AA of the tokens (WP1), no Naive default colour (WP1),
no literal or brand name outside the theme module except the allowlist (WP2), tags (WP4), 390px for
the shell (WP6). `pnpm build`, `pnpm lint`, `pnpm test` and `mise run e2e` stay green.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/coding-convention/frontend-folder-structure.md` (layout, "Where things go", "Enforcement") | `shared/theme/` segment; colours come from its tokens (`var(--app-…)` in styles, the palette in TS); the colour-literal guard spec |
| Text | `docs/agentic-development.md`, "Documentation and screenshots" | both themes: dark in `docs/screenshots/`, light in `docs/screenshots/light/`, the report covers both |
| Text | `docs/development.md` (the `mise run screenshots` line) | takes dark and light |
| Text | `docs/user-guide.md`, new section "Appearance" after "Language" | the app follows the system's light or dark mode; dashboard in both, side by side |
| Screenshot | every `docs/screenshots/*.png`, retaken | same pages and data as their shot tests today: the new header, panels, tables and tags |
| Screenshot | `docs/screenshots/light/*.png`, new | the same set in the light theme |
| Screenshot | `run-reports.png`, `run-debates.png`, `run-stats.png`, `run-table-chart.png` (and light), now taken by shot tests | the Reports, Debates and Stats tabs of a replayed run; a fundamentals table with its chart |

## Out of scope

- Page-specific styles, tables' number alignment, the agent pipeline and the run log:
  `193-data-pages-and-tables`. Charts, the reports page and `MarkdownView`: `193-charts-and-reports`.
  Login, change password, landing and preview pages: `193-login-and-public-pages`.
- A manual light / dark switch: the app keeps following the system setting.

## Open questions

- Commit the light screenshots (`docs/screenshots/light/`, about 22 more PNGs retaken with every
  page change), or take them only for the pull request? **Recommended: commit them**, so the pull
  request's *Files changed* shows each page in both themes, as the issue asks, without manual
  uploads; the alternative is `SCREENSHOT_COLOR_SCHEME=light` writing into `build/` and the
  developer attaching them by hand.
- The issue's light `up` / `down` and dark muted grey fail AA as text. **Recommended: keep them for
  fills and chart lines, and add darker / lighter `*Text` variants for text and tag labels** (WP1's
  test decides the exact values).
- A new frontend convention (colours only from `shared/theme`, checked by a spec) is introduced.
  **Recommended: yes**, as described, instead of a new tool such as Stylelint.
