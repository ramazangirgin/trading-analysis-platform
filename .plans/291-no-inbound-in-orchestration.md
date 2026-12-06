# Plan: No inbound packages in orchestration

- **Issue**: #291 (No inbound packages in orchestration)
- **Plan**: 1 of 1 for this issue; depends on: none
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

An orchestration feature no longer borrows the domains' port vocabulary: its use case beans and
their helper beans live at the root of the feature package (`orchestration.<feature>`), next to
its `model` and `config` sub-packages, and no `inbound` package is left in `orchestration`. The
package-structure document and the ArchUnit rules describe and enforce that layout, so a reader
knows that `inbound` always means a domain's port interfaces.

## Affected parts and their conventions

- Backend, `:backend:orchestration`, `:backend:bff:impl`, `:backend` (ArchUnit and integration
  tests): [backend-java-package-structure.md](../docs/coding-convention/backend-java-package-structure.md),
  [backend-java-checkstyle.md](../docs/coding-convention/backend-java-checkstyle.md).

## Design

- **Target layout: the feature root.** `orchestration.<feature>` holds the `*UseCase` beans and
  their helper beans (`PreviewCutter`); `model` and `config` stay as they are. Reasons: a feature
  package is already one use case area, so a sub-package for its beans adds a level with no
  meaning of its own; the helper bean stays package-private next to the use cases that call it;
  and it matches `bff.delegate.impl`, whose root holds its beans. Rejected: a `usecase`
  sub-package (`PreviewCutter` is not a use case, and the name would only rename `inbound`), and
  `service` (the domains' `*Service` term, guarded by `services_live_in_service_packages`).
- **Rules after the change** (`OrchestrationArchitectureTest`, `ArchitectureTest`):
  - `module_root_packages_hold_no_classes` no longer lists `….orchestration.*`; `….orchestration`
    stays.
  - `use_cases_live_in_orchestration_inbound_packages` becomes
    `use_cases_live_in_orchestration_feature_roots` (`….orchestration.*`).
  - `orchestration_use_cases_are_concrete_beans` checks the feature roots.
  - `orchestration_inbound_packages_hold_only_beans` becomes
    `orchestration_feature_roots_hold_only_beans`.
  - `orchestration_features_follow_the_domain_core_shape` becomes
    `orchestration_feature_sub_packages_are_model_or_config`: only `model` and `config`, so an
    `inbound` package fails the build.
  - The `ORCHESTRATION_INBOUND` constant goes.
- **Order, so every package leaves the build green.** WP1 makes the rules accept both the feature
  root and `inbound`; WP2 to WP6 move one or two features each; WP7 drops `inbound` from the
  rules. A move is `git mv` of the class and its test, so history follows, then the package line
  and the imports of the classes that use it.
- Visibility does not change: the use cases stay `public` (the BFF and `:backend` tests use them),
  `PreviewCutter` stays package-private.
- `PreviewSettings` is already in `preview.config` (#292) and does not move.

## Work packages

Packages without a dependency between them can be implemented in parallel. WP2 to WP6 each move
the classes and tests of their feature(s) from `orchestration.<feature>.inbound` to
`orchestration.<feature>` (main and test source sets of `artifact/backend/orchestration`) and fix
the imports of the files listed.

### WP1: ArchUnit accepts the feature root

- **Status**: done
- **Depends on**: none
- **Files**: `artifact/backend/src/test/java/tr/girgin/backend/trading/analysis/platform/OrchestrationArchitectureTest.java`,
  `artifact/backend/src/test/java/tr/girgin/backend/trading/analysis/platform/ArchitectureTest.java`
- **Steps**:
  - [x] Apply the rule changes of "Design" with the new names, but let each rule accept
    `orchestration.*.inbound` as well as the feature root, so nothing moved yet still passes.
- **Tests**: `mise run gradle :backend:test --tests '*ArchitectureTest'` passes with no class
  moved.

### WP2: Move analysisdefaults and analysisstart

- **Status**: done
- **Depends on**: WP1
- **Files**: `ManageAnalysisDefaultsUseCase`, `StartAnalysisWithDefaultsUseCase` and their tests;
  `bff/impl/.../SettingsApiDelegateImpl.java`, `bff/impl/.../AnalysesApiDelegateImpl.java`
- **Steps**:
  - [x] Move both features together: `StartAnalysisWithDefaultsUseCase` and its test import
    `ManageAnalysisDefaultsUseCase`.
- **Tests**: the moved `*UseCaseTest`s pass in their new package; `mise run gradle
  :backend:orchestration:test :backend:bff:impl:compileJava`.

### WP3: Move analysisview and health

- **Status**: done
- **Depends on**: WP1
- **Files**: `ViewAnalysesUseCase`, `SystemHealthUseCase` and their tests;
  `bff/impl/.../AnalysesApiDelegateImpl.java`, `bff/impl/.../HealthApiDelegateImpl.java`
- **Steps**:
  - [x] Move the classes and fix the two delegates' imports.
- **Tests**: the moved `*UseCaseTest`s pass in their new package; `:backend:bff:impl` compiles.

### WP4: Move ownership

- **Status**: done
- **Depends on**: WP1
- **Files**: `AssignAnalysisOwnersUseCase`, `AssignPresetOwnersUseCase` and their tests;
  `artifact/backend/src/test/.../AnalysisOwnershipIntegrationTest.java`,
  `artifact/backend/src/test/.../PresetOwnershipIntegrationTest.java`
- **Steps**:
  - [x] Move the classes and fix the integration tests' imports.
- **Tests**: the moved `*UseCaseTest`s and both ownership integration tests pass.

### WP5: Move preview

- **Status**: done
- **Depends on**: WP1
- **Files**: `GetAnalysisPreviewUseCase`, `ListAnalysisPreviewsUseCase`, `PreviewCutter`, the two
  use case tests; `bff/impl/.../PublicAnalysesApiDelegateImpl.java`
- **Steps**:
  - [x] Move the three classes together (`PreviewCutter` is package-private).
- **Tests**: the moved `*UseCaseTest`s pass; `PreviewSettingsTest` is untouched and passes.

### WP6: Move report

- **Status**: open
- **Depends on**: WP1
- **Files**: `GetAnalysisPricesUseCase`, `GetAnalysisReportUseCase`, `ImportExistingRunsUseCase`
  and their tests; `bff/impl/.../AnalysesApiDelegateImpl.java`, `bff/impl/.../ReportsApiDelegateImpl.java`
- **Steps**:
  - [ ] Move the classes and fix the two delegates' imports.
- **Tests**: the moved `*UseCaseTest`s pass; `:backend:bff:impl` compiles.

### WP7: Drop inbound from the orchestration rules

- **Status**: open
- **Depends on**: WP2, WP3, WP4, WP5, WP6
- **Files**: `artifact/backend/src/test/java/tr/girgin/backend/trading/analysis/platform/OrchestrationArchitectureTest.java`
- **Steps**:
  - [ ] Remove the `inbound` alternative WP1 added, so the rules are exactly those of "Design".
  - [ ] Check that no `orchestration.*.inbound` package or import is left in `artifact/`.
- **Tests**: `mise run gradle :backend:test --tests '*ArchitectureTest'` passes.

## Tests

The issue is done when `find artifact/backend/orchestration -type d -name inbound` finds nothing,
`orchestration_feature_sub_packages_are_model_or_config` fails for a class put back into an
`inbound` package (checked by hand once, not committed), and `mise run build` is green.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/coding-convention/backend-java-package-structure.md`, "Package layout" block | `orchestration/<feature>/` lists `*UseCase` and helper beans at its root, then `model/` and `config/`; no `inbound/` |
| Text | same document, paragraph after the block ("A module's root package …") | `….orchestration.<feature>` no longer holds only its `package-info` |
| Text | same document, "Where each class kind goes" | the `*UseCase` row, the "Orchestration feature sub-packages" row and the "Top-level class in `orchestration.<f>.inbound`" row name the feature root, `model`/`config` and the new rule names; the "Orchestration `*UseCase`" row and the model rows (`orchestration.<f>.model`) stay, since `model` is unchanged |
| Text | `CLAUDE.md` | none: it says only "one package per feature", which stays true |
| Screenshot | none | no UI change |

## Out of scope

- Whether `PreviewSettings` belongs in `model` (the issue leaves it to its own issue; today it is in
  `config`).
- Renaming the use cases or the `*UseCase` suffix, and the `TAP-D9` naming rule (#275), which
  already covers `*UseCase` by type name and is not affected by the package.
