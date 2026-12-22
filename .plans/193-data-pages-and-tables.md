# Plan: Data pages and tables in the new style

- **Issue**: #193 (UI style modelled on TradingView instead of Naive UI defaults)
- **Plan**: 2 of 4 for this issue; depends on: `193-theme-tokens-and-shell`
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

The pages where users work with analyses and settings (dashboard, analyses, run detail, compare,
new analysis, settings, users, roles) and their tables, agent pipeline and run log use the theme
tokens of plan 1: tighter spacing, dense tables with right-aligned tabular numbers and green / red
for positive / negative values, debate turns and log lines in the up / down / accent / warn
colours, and no colour literal left in these files. They work at 390px width.

## Affected parts and their conventions

- Frontend (`artifact/frontend/src`): [frontend-folder-structure.md](../docs/coding-convention/frontend-folder-structure.md)
  (and its theme rules, added by plan 1), [repository-code-comments.md](../docs/coding-convention/repository-code-comments.md).
- End-to-end tests (`e2e/`): the existing tests and `e2e/tests/narrow-width.e2e.ts` from plan 1.

## Design

- Panel chrome and table density come from plan 1's Naive overrides; this plan only changes what
  the pages and components set themselves: `NSpace` / grid gaps (12px between panels on the
  dashboard and run pages instead of the 24px used now), their own CSS (`var(--app-…)` instead of
  literals and `opacity` greys), and the table columns.
- **Tables** (`AnalysisTable`, `PresetManager`, `UserManager`, `RoleManager`, the keys table in
  `SettingsPage`): numeric columns (cost, tokens, durations, counts) get `align: 'right'` and the
  `num` class of plan 1; a signed value (a price change or a difference) is coloured with
  `--app-up-text` / `--app-down-text`. A table wider than 390px scrolls inside its own container
  (`scroll-x`), never the page.
- **`CompareTable`**: the "differs" highlight and its legend swatch use `--app-warn-soft`, borders
  `--app-border`, the sticky label column `--app-panel`.
- **`AgentPipeline`**: running agent in the accent colour, done in up, failed in down, pending
  muted; connectors are 1px `--app-border`.
- **`RunLog`**: error lines `--app-down-text`, warning lines `--app-warn-text`, monospace stays.
- **`RunDetailPage`**: the debate turn borders: bull / aggressive up, bear / conservative down,
  judges accent, neutral `--app-border`; the feed separators `--app-border`; the stats grid uses
  the tabular `num` style.

## Work packages

### WP1: Analysis components

- **Status**: done
- **Depends on**: none
- **Files**: `artifact/frontend/src/features/analysis/components/AnalysisTable.vue`,
  `CompareTable.vue`, `AgentPipeline.vue`, `RunLog.vue` (all in `features/analysis/components/`)
- **Tests**: `compareView.spec.ts` and `runView.spec.ts` unchanged and green; the e2e tests
  `analysis.e2e.ts`, `compare.e2e.ts`, `partial.e2e.ts` stay green (they select by text and role,
  not by colour).

### WP2: Run pages

- **Status**: open
- **Depends on**: none
- **Files**: `artifact/frontend/src/pages/DashboardPage.vue`, `RunsPage.vue`, `RunDetailPage.vue`,
  `ComparePage.vue`, `NewAnalysisPage.vue` (all in `src/pages/`)
- **Tests**: `analysis.e2e.ts`, `sharing.e2e.ts`, `analysis-defaults.e2e.ts` stay green.

### WP3: Settings and admin pages

- **Status**: open
- **Depends on**: none
- **Files**: `artifact/frontend/src/pages/SettingsPage.vue`, `UsersPage.vue`, `RolesPage.vue`
- **Tests**: `settings.e2e.ts`, `users.e2e.ts`, `roles.e2e.ts` stay green.

### WP4: Settings, users and roles components

- **Status**: open
- **Depends on**: none
- **Files**: `artifact/frontend/src/features/settings/components/PresetManager.vue`,
  `features/settings/components/AnalysisDefaultsCard.vue`, `features/users/components/UserManager.vue`,
  `features/roles/components/RoleManager.vue`, `features/roles/components/PermissionChecklist.vue`,
  `features/health/components/HealthAlerts.vue`
- **Tests**: `presetColumns.spec.ts` (the alignment of the numeric preset columns, if the column
  definitions live there), `preset-ownership.e2e.ts` and `users.e2e.ts` stay green.

### WP5: Guards

- **Status**: open
- **Depends on**: WP1, WP2
- **Files**: `artifact/frontend/src/shared/theme/colourLiterals.spec.ts`, `e2e/tests/narrow-width.e2e.ts`
- **Steps**:
  - [ ] Remove `RunDetailPage.vue`, `CompareTable.vue` and `RunLog.vue` from the allowlist.
  - [ ] Add the analyses, run detail (replayed run), compare, new analysis, settings, users and
        roles pages to the 390px check.
- **Tests**: both files pass.

## Tests

Each work package's tests; together they prove the issue's "tables" and "ratings and statuses"
criteria on these pages, and 390px for them.

## Docs to update

| What | Where | Change |
|---|---|---|
| Screenshot | `docs/screenshots/` and `docs/screenshots/light/`: `dashboard`, `analyses`, `run-decision`, `run-live`, `run-share`, `run-debates`, `run-stats`, `compare`, `new-analysis`, `new-analysis-readonly`, `settings`, `presets`, `users`, `roles`, retaken | the same pages and data as their shot tests: new spacing, table alignment, pipeline, debate and log colours |
| Text | none | the user guide describes what the pages do, not their colours |

## Out of scope

- Charts, `MarkdownView` and the reports page: `193-charts-and-reports`.
- Login, change password, landing, preview, About and not-found pages: `193-login-and-public-pages`.
