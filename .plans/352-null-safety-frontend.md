# Plan: Close the null-safety gaps in the frontend and e2e

- **Issue**: #352 (Null safety checked at build time: Java (NullAway), TypeScript and Python)
- **Plan**: 2 of 5 for this issue; depends on: 352-null-safety-ta-runner (its convention document)
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

Reading an array or record entry that may be missing, silencing the compiler with `!`, or checking
for a null that the type rules out fails `mise run check` and CI, where `strict` alone lets it pass.

## Affected parts and their conventions

- Frontend: [folder structure](../docs/coding-convention/frontend-folder-structure.md)
- Whole repository: [changing a convention](../docs/coding-convention/README.md#changing-a-convention),
  [code comments](../docs/coding-convention/repository-code-comments.md)

## Design

Each option was measured on the current code:

| Option | Findings | Decision |
|---|---|---|
| `noUncheckedIndexedAccess` | frontend 10 (9 in specs), e2e 5 | On, in all three `tsconfig` files |
| `no-non-null-assertion` | 27 in app code, 34 in specs | On, except in `*.spec.ts` |
| `no-unnecessary-condition` | 7 in app code, with the flag above on | On, except in `*.spec.ts` |
| `no-unsafe-*` | 13 in app code | Off: ESLint cannot resolve `.vue` imports in `.ts` files, so they report correct code (`app/main.ts`) |
| `strict-boolean-expressions` | 36 | Off: a style rule here; the compiler already checks the dereference |
| `exactOptionalPropertyTypes` | 22, mostly props of Naive UI | Off: clashes with library types |

- **`!` stays allowed in specs and in e2e**: a wrong one fails the test, which is what it is for.
- **Only the two rules are added, not a typed preset.** `recommendedTypeChecked` brings unrelated
  rules (`unbound-method`, `require-await`, ...). A config block in `eslint.config.js` for
  `src/**/*.{ts,vue}` turns on `parserOptions.projectService` with `extraFileExtensions: ['.vue']`
  and the rules. This works with the TypeScript 6 package of #105 and needs no new dependency. Lint
  takes about 7 s instead of 2 s.
- **No run-time validation (zod, valibot).** The UI and the backend ship in one jar, so they are
  always the same version, and the API types are generated from the backend's OpenAPI.
- **A finding is fixed by narrowing** (`if`, `?.`, `??`, iterating instead of indexing). An
  `eslint-disable` needs a reason. A condition reported as unnecessary is removed only when the
  backend cannot send null there; otherwise the type in `shared/api/types.ts` is wrong and is corrected.

## Work packages

### WP1: Checked index access in the frontend

- **Status**: done
- **Depends on**: none
- **Files**: `artifact/frontend/tsconfig.json`; in its src folder:
  `pages/RunDetailPage.vue`, `features/analysis/api.spec.ts`, `features/preview/api.spec.ts`,
  `features/settings/api.spec.ts`, `shared/api/client.spec.ts`, `shared/theme/chartPalette.spec.ts`,
  `shared/theme/tokens.spec.ts`
- **Steps**:
  - [x] Turn the flag on and fix the findings
- **Tests**: `pnpm run type-check` and the Vitest suite pass

### WP2: Checked index access in e2e and the build configuration

- **Status**: open
- **Depends on**: none
- **Files**: `artifact/frontend/tsconfig.node.json` (no findings), `e2e/tsconfig.json`,
  `e2e/screenshots/landing.shot.ts`, `e2e/tests/analysis-defaults.e2e.ts`
- **Steps**:
  - [ ] Turn the flag on and fix the findings
- **Tests**: both type-checks pass; `analysis-defaults.e2e.ts` passes

### WP3: Reports feature without `!`

- **Status**: open
- **Depends on**: WP1
- **Files**: in `artifact/frontend/src/features/reports`: `model/tableChart.ts`,
  `model/tableChart.spec.ts`, `model/reportDocument.ts`, `model/reportLanguage.ts`, `components/PriceChart.vue`
- **Steps**:
  - [ ] Replace the assertions (most are in `tableChart.ts`) and the unnecessary condition
- **Tests**: the existing specs pass; `tableChart.spec.ts` gets a table with a row shorter than its header

### WP4: Other features without `!`

- **Status**: open
- **Depends on**: WP1
- **Files**: in `artifact/frontend/src/features`: `analysis/components/AnalysisTable.vue`,
  `analysis/components/CompareTable.vue`, `analysis/model/runView.ts`, `auth/model/permissions.ts`,
  `settings/components/PresetManager.vue`
- **Steps**:
  - [ ] Replace the assertions and the unnecessary conditions
- **Tests**: the existing specs pass

### WP5: Pages without `!`, and the rules on

- **Status**: open
- **Depends on**: WP3, WP4
- **Files**: `artifact/frontend/eslint.config.js`; in `artifact/frontend/src/pages`:
  `NewAnalysisPage.vue`, `ReportsPage.vue`, `RunDetailPage.vue`, `SettingsPage.vue`
- **Steps**:
  - [ ] Replace the assertions, then add the config block
- **Tests**: `pnpm lint` passes; a deliberate `!` and an unchecked `list[0].x` in a `.ts` and in a
  `.vue` file each fail `mise run check`; they are not committed

## Tests

Each work package's tests, and `mise run e2e` once at the end, since the pages have no specs of their own.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/coding-convention/repository-null-safety.md` | Section for the frontend and e2e: the flag, the two rules, the exception for specs, how to fix a finding, the options turned down and why |
| Text | `docs/coding-convention/README.md` "How the conventions are enforced" | The compiler flag and the typed ESLint rules |

No screenshots: no page changes its look.

## Out of scope

- One TypeScript version (#105).
- Generating which API fields may be null: `shared/api/types.ts` still lists them by hand. It
  becomes possible once the DTOs carry `@Nullable` (plan 5 of 5), and needs an issue of its own.
