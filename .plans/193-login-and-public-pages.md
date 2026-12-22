# Plan: Login and public pages in the new style

- **Issue**: #193 (UI style modelled on TradingView instead of Naive UI defaults)
- **Plan**: 4 of 4 for this issue; depends on: `193-theme-tokens-and-shell`, `193-data-pages-and-tables`,
  `193-charts-and-reports`
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

The pages a visitor or a user without a session sees (login, change password, landing, preview,
About, not found) use the theme: a centred panel on the background colour for login and change
password, the landing and preview pages in the same panels and tokens. With it no colour literal is
left outside the theme module, the guard's allowlist is gone, and every page is checked at 390px.
This plan closes the issue.

## Affected parts and their conventions

- Frontend (`artifact/frontend/src`): [frontend-folder-structure.md](../docs/coding-convention/frontend-folder-structure.md),
  [repository-code-comments.md](../docs/coding-convention/repository-code-comments.md).
- End-to-end tests (`e2e/`): the existing tests and `e2e/tests/narrow-width.e2e.ts`.

## Design

- **Login and change password**: one centred panel (max width about 360px) on `--app-bg`, the
  app's name above it, the form fields and the primary button full width; the disclaimer and the
  link back to the landing page below the panel, muted.
- **Landing page**: the hero and the feature list as flat panels; the **Log in** button in the
  accent.
- **Preview page**: `PreviewCard` and `SignUpCallToAction` as panels; `LockedSection`'s blur
  overlay and border use `--app-panel` / `--app-border` tints from the tokens instead of grey
  `rgba`; `PreviewCard`'s white text on the rating colour takes the tag colours of plan 1.
- **About and not-found pages**: their spacing and muted text from the tokens.
- **Guard**: the allowlist of `colourLiterals.spec.ts` is empty after `PreviewCard.vue` and
  `LockedSection.vue`, so it is removed; from here on any literal outside `shared/theme` fails.

## Work packages

### WP1: Public and auth pages

- **Status**: done. Deviation from the design: the disclaimer stays in the compact line of the
  header (`App.vue`) on the login page, as `docs/login-and-backend.md` describes; only the link
  back to the landing page moved below the panel.
- **Depends on**: none
- **Files**: `artifact/frontend/src/pages/LoginPage.vue`, `ChangePasswordPage.vue`, `LandingPage.vue`,
  `PreviewPage.vue`, `AboutPage.vue`, `NotFoundPage.vue` (all in `src/pages/`)
- **Tests**: `auth.e2e.ts`, `password.e2e.ts`, `disclaimer.e2e.ts`, `partial.e2e.ts` stay green.

### WP2: Auth forms

- **Status**: done
- **Depends on**: none
- **Files**: `artifact/frontend/src/features/auth/components/LoginForm.vue`,
  `features/auth/components/ChangePasswordForm.vue`
- **Tests**: `auth.e2e.ts` and `password.e2e.ts` stay green.

### WP3: Preview components

- **Status**: done
- **Depends on**: none
- **Files**: `artifact/frontend/src/features/preview/components/PreviewCard.vue`, `LockedSection.vue`,
  `SignUpCallToAction.vue`, `components.spec.ts` (all in `features/preview/components/`)
- **Tests**: `components.spec.ts` keeps proving what each component renders; nothing in it depends
  on a colour.

### WP4: Guards

- **Status**: done
- **Depends on**: WP1, WP2, WP3
- **Files**: `artifact/frontend/src/shared/theme/colourLiterals.spec.ts`, `e2e/tests/narrow-width.e2e.ts`
- **Steps**:
  - [x] Remove the allowlist.
  - [x] Add login and landing (without a session), change password, preview (a partial run) and
        About to the 390px check, so every route of `app/router/routes.ts` is in it.
- **Tests**: both files pass; the guard fails on a literal added to any file outside `shared/theme`.

## Tests

The issue's acceptance criteria, all together: tokens in every page (the guard with no allowlist),
WCAG AA (plan 1's `tokens.spec.ts`), ratings and statuses (plan 1's tag specs), 390px on every route
(`narrow-width.e2e.ts`), no brand name (the guard), `pnpm build`, `pnpm lint`, `pnpm test` and
`mise run e2e`.

## Docs to update

| What | Where | Change |
|---|---|---|
| Screenshot | `docs/screenshots/` and `docs/screenshots/light/`: `login`, `change-password`, `landing`, `preview`, `about`, retaken | the same pages and data as their shot tests: centred panel, landing and preview panels |
| Text | `docs/coding-convention/frontend-folder-structure.md`, "Enforcement" | the colour-literal guard has no exceptions any more |

## Out of scope

- Everything restyled by the earlier plans of this issue.
