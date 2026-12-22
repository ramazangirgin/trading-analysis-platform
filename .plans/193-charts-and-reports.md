# Plan: Charts and reports in the new style

- **Issue**: #193 (UI style modelled on TradingView instead of Naive UI defaults)
- **Plan**: 3 of 4 for this issue; depends on: `193-theme-tokens-and-shell`, `193-data-pages-and-tables`
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

Charts and reports use the theme: the chart palette starts with the accent blue, the price chart
draws up and down in the up / down colours with thin dashed grid lines on the panel background, and
reports keep a comfortable reading width with headings, tables and quotes in the theme's colours, in
light and dark. The exported HTML report uses the light palette instead of its own colours.

## Affected parts and their conventions

- Frontend (`artifact/frontend/src`): [frontend-folder-structure.md](../docs/coding-convention/frontend-folder-structure.md)
  (shared `charts` and `theme` segments, the `reports` feature; `PriceChart` stays lazily loaded),
  [repository-code-comments.md](../docs/coding-convention/repository-code-comments.md).

## Design

- **Chart palette moves into `shared/theme`** (`chartPalette.ts`): one home for every colour, so
  the guard of plan 1 needs no exception for charts. Eight series colours per mode, the first the
  accent, the others kept distinguishable from `up` and `down` (the dataviz skill's palette as the
  starting point, re-checked against the panel background: ≥ 3:1 for lines and bars).
- **`useChartTheme`** (`shared/charts/useChart.ts`) takes the series, `up`, `down`, `panel`,
  `border`, `textMuted` and font from `useAppTheme()`'s palette instead of `useThemeVars()` and the
  local `PALETTE`; split lines become `type: 'dashed'`, width 1.
- **`PriceChart`**: the close line in the accent, volume bars in up or down by the day's close
  against the previous close, background `panel`. **`ReportTableChart`**: negative bars in down,
  dashed grid, legend's switched-off colour from `textMuted`.
- **`MarkdownView`**: a max reading width (about 80ch) and line height 1.6 in the report body;
  headings, table borders, header cells, code and quotes from `var(--app-…)`; numeric table cells
  tabular. `ReportsPage` side panes and its contents list use the tokens instead of grey `rgba`.
- **Exported report** (`reportDocument.ts`): the `<style>` block is built from the light palette of
  `shared/theme/tokens.ts` (the export stays light, it is printed); the layout rules stay.

## Work packages

### WP1: Chart theme

- **Status**: done
- **Depends on**: none
- **Files**: `artifact/frontend/src/shared/theme/chartPalette.ts`, `chartPalette.spec.ts`,
  `artifact/frontend/src/shared/charts/useChart.ts`
- **Tests**: `chartPalette.spec.ts`: the first series colour is the accent in both modes, the
  series are distinct, each has ≥ 3:1 contrast on `panel`, none equals `up` or `down`.

### WP2: Report components

- **Status**: done
- **Depends on**: WP1
- **Files**: `artifact/frontend/src/features/reports/components/PriceChart.vue`,
  `ReportTableChart.vue`, `MarkdownView.vue`, `artifact/frontend/src/features/reports/model/reportDocument.ts`,
  `reportDocument.spec.ts`
- **Tests**: `reportDocument.spec.ts`: the exported HTML's style uses the light tokens and contains
  no colour that is not in them; `tableChart.spec.ts` stays green.

### WP3: Reports page and guards

- **Status**: done
- **Depends on**: WP1, WP2
- **Files**: `artifact/frontend/src/pages/ReportsPage.vue`,
  `artifact/frontend/src/shared/theme/colourLiterals.spec.ts`, `e2e/tests/narrow-width.e2e.ts`
- **Steps**:
  - [x] Remove `useChart.ts`, `ReportsPage.vue`, `MarkdownView.vue` and `reportDocument.ts` from the
        guard's allowlist.
  - [x] Add the reports page with an opened report to the 390px check (the side panes stack).
- **Tests**: both files pass; `reports.e2e.ts` stays green.

## Tests

Each work package's tests; together they prove the issue's chart and report items.

## Docs to update

| What | Where | Change |
|---|---|---|
| Screenshot | `docs/screenshots/` and `docs/screenshots/light/`: `reports`, `run-decision` (price chart), `run-reports`, `run-table-chart`, `compare` (report columns), `preview` (report excerpts), retaken | the same pages and data as their shot tests: chart colours, dashed grid, report typography |
| Text | none | `docs/user-guide.md` "8. Reports and export" describes the export's content, not its colours |

## Out of scope

- Login, change password, landing, preview layout, About and not-found pages:
  `193-login-and-public-pages`.
- A dark variant of the exported report.
