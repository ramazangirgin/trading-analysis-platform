# Plan: NullAway in the adapters and orchestration

- **Issue**: #352 (Null safety checked at build time: Java (NullAway), TypeScript and Python)
- **Plan**: 4 of 5 for this issue; depends on: 352-null-safety-backend-core
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

A possible `null` dereference is a compile error in the five domain adapters and in orchestration
too, in main and in test code. Only the BFF and the tests of `:backend` are still exempt, until plan 5.

## Affected parts and their conventions

- Backend: [package structure](../docs/coding-convention/backend-java-package-structure.md),
  [persistence](../docs/coding-convention/backend-java-persistence.md)
- Whole repository: `docs/coding-convention/repository-null-safety.md` (from plans 1 and 3),
  [code comments](../docs/coding-convention/repository-code-comments.md)

## Design

The rules, for tests too, and the build setup are those of plan 3; each module leaves the convention
plugin's two sets (main code, tests) as its parts are converted. New decisions:

- **Entities follow the migrations.** The field and accessors of every column without `NOT NULL` are
  `@Nullable`, and so is the domain component it maps to. The audit fields and the version are too:
  they are null before the first save.
- **`AttributeConverter`s** take and return `@Nullable`: Hibernate calls them with `null`.
- **`CsvPriceCacheAdapter`** already checks that every column is there, but NullAway cannot carry that
  from the check to the later map lookups. The column positions move into a small private record,
  built after the check, instead of a suppression.

## Work packages

### WP1: Analysis adapter, event lines

- **Status**: open
- **Depends on**: none
- **Files**: in `domain/analysis/adapter`, package `eventline`: `RunnerOutputLine`,
  `RunnerOutputLineParser`, `RunnerOutputLineToRunEventMapper`, `RunnerOutputLineToRunStatsMapper`,
  `StringToInstantMapper`, `StringToRatingMapper`, `StringToRunEventTypeMapper`, `StringToRunOutcomeMapper`
- **Steps**:
  - [ ] Annotate and fix the findings
- **Tests**: the package's existing tests

### WP2: Analysis adapter, persistence and runner

- **Status**: open
- **Depends on**: WP1
- **Files**: in `domain/analysis/adapter`: `AnalysisEntity`, `RunStatsEmbeddable`,
  `OwnerIdAttributeConverter`, `JpaAnalysisRepositoryAdapter`, `DockerRunnerAdapter`,
  `ProcessRunnerAdapter`, `EnvFileCredentialsAdapter`; the convention plugin
- **Steps**:
  - [ ] Annotate, fix the findings, and take the module out of the set for main code
- **Tests**: the module's existing tests

### WP3: Identity adapter

- **Status**: open
- **Depends on**: none
- **Files**: in `domain/identity/adapter`: `UserEntity`, `RoleEntity`, `AnalysisLimitsEmbeddable`,
  `UsernameAttributeConverter`, `PasswordHashAttributeConverter`, `RoleIdAttributeConverter`,
  `JpaUserRepositoryAdapter`; the convention plugin
- **Steps**:
  - [ ] Annotate, fix the findings, and take the module out of the set for main code
- **Tests**: the module's existing tests

### WP4: Settings adapter

- **Status**: open
- **Depends on**: none
- **Files**: in `domain/settings/adapter`: `PresetEntity`, `AnalysisDefaultsEntity`,
  `OwnerIdAttributeConverter`, `JpaPresetRepositoryAdapter`, `DotenvSecretStoreAdapter`,
  `JpaAnalysisDefaultsRepositoryAdapterTest`; the convention plugin
- **Steps**:
  - [ ] Annotate, fix the findings, and take the module out of both sets
- **Tests**: the module's existing tests

### WP5: Report adapter

- **Status**: open
- **Depends on**: none
- **Files**: in `domain/report/adapter`: `CsvPriceCacheAdapter`, `JsonRunHistoryAdapter`,
  `FileSystemDataDirWatchAdapter`; the convention plugin
- **Steps**:
  - [ ] Annotate, fix the findings, and take the module out of both sets
- **Tests**: the module's existing tests

### WP6: Catalog adapter

- **Status**: open
- **Depends on**: none
- **Files**: in `domain/catalog/adapter`: `DockerEngineInfoAdapter`, `TaRunnerEngineInfoAdapter`,
  `CatalogJson`; the convention plugin
- **Steps**:
  - [ ] Annotate `CatalogJson`, fix what is left after plan 3 made the exception's cause optional, and take the module out of both sets
- **Tests**: the module's existing tests

### WP7: Orchestration

- **Status**: open
- **Depends on**: none
- **Files**: in `orchestration`: `AnalysisOwner`, `AnalysisView`, `AnalysisPreviewSummary`,
  `ViewAnalysesUseCase`, `PreviewCutter`, `ImportExistingRunsUseCase`, `ManageAnalysisDefaultsUseCase`; the convention plugin
- **Steps**:
  - [ ] Annotate, fix the findings, and take the module out of the set for main code
- **Tests**: the module's existing tests

### WP8: Tests of the analysis and identity adapters

- **Status**: open
- **Depends on**: WP2, WP3
- **Files**: in `domain/analysis/adapter`: `JpaAnalysisRepositoryAdapterTest`, `JpaAnalysisOwnerTest`,
  `RunnerOutputLineToRunEventMapperTest`; in `domain/identity/adapter`: `JpaIdentityRepositoryTest`,
  `AnalysisLimitsEmbeddableToAnalysisLimitsMapperTest`; the convention plugin
- **Steps**:
  - [ ] Fix the findings, and take both modules out of the set for tests
- **Tests**: both modules' tests

### WP9: Tests of orchestration, health and report

- **Status**: open
- **Depends on**: WP7
- **Files**: in `orchestration`: `ImportExistingRunsUseCaseTest`, `SystemHealthUseCaseTest`
- **Steps**:
  - [ ] Fix the findings in these files
- **Tests**: the module's tests

### WP10: Other tests of orchestration

- **Status**: open
- **Depends on**: WP9
- **Files**: in `orchestration`: `AssignAnalysisOwnersUseCaseTest`, `AssignPresetOwnersUseCaseTest`,
  `GetAnalysisPreviewUseCaseTest`, `ListAnalysisPreviewsUseCaseTest`, `ManageAnalysisDefaultsUseCaseTest`,
  `StartAnalysisWithDefaultsUseCaseTest`, `ViewAnalysesUseCaseTest`; the convention plugin
- **Steps**:
  - [ ] Fix the findings, and take the module out of the set for tests
- **Tests**: the module's tests

## Tests

Each work package's tests, then `mise run build`, whose repository tests run the entities and
converters against PostgreSQL.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/coding-convention/repository-null-safety.md` | Only the BFF and the tests of `:backend` are left in the list of modules to come; add the rules for entities and converters |
| Text | `docs/coding-convention/backend-java-persistence.md` | A nullable column's field and accessors are `@Nullable`, with the link |

No screenshots: nothing in the UI changes.

## Out of scope

- The BFF and the tests of `:backend`: plan 5 of 5.
- Error Prone's warnings (#11), and replacing nulls with `Optional` or empty collections (#347).
