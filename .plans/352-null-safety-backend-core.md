# Plan: NullAway in the backend, domain cores and libraries first

- **Issue**: #352 (Null safety checked at build time: Java (NullAway), TypeScript and Python)
- **Plan**: 3 of 5 for this issue; depends on: 352-null-safety-ta-runner (its convention document)
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

Error Prone and NullAway run in every backend compilation. In the five domain cores, the two
libraries and the application module, dereferencing or passing on a possible `null` is a compile
error, and the signatures say with `@Nullable` where `null` is allowed. The test code and test
fixtures of the cores and libraries are held to the same rule. The rest follows in plans 4 and 5.

## Affected parts and their conventions

- Backend: [package structure](../docs/coding-convention/backend-java-package-structure.md),
  [Checkstyle](../docs/coding-convention/backend-java-checkstyle.md),
  [persistence](../docs/coding-convention/backend-java-persistence.md)
- Build: [dependency hygiene](../docs/coding-convention/repository-dependency-hygiene.md)
- Whole repository: [changing a convention](../docs/coding-convention/README.md#changing-a-convention),
  [code comments](../docs/coding-convention/repository-code-comments.md)

## Design

The setup was tried on the whole backend: it compiles on Java 25 and passes the dependency analysis.
NullAway reports 123 findings in main code and 582 in test code. Annotating main code and the test
helpers' parameters settles all but about 140 of the test findings.

- **All of it is in the convention plugin** `tradinganalysisplatform.java-library`, with
  `net.ltgt.errorprone` 5.2.0, Error Prone 2.53.0 and NullAway 0.14.4 in the version catalog (Error
  Prone 2.54.0 is only 16 days old and was not tried). JSpecify's version comes from Spring Boot's BOM.
  The plugin adds `org.jspecify:jspecify` to every source set (`testFixtures` does not see a module's
  `implementation`) and permits it as unused in main and test, like the test starter.
- **`NullAway:AnnotatedPackages=tr.girgin.backend` instead of `@NullMarked`.** Everything of ours is
  non-null unless marked `@Nullable`, so a new package cannot be forgotten. No `package-info.java` is
  needed: the findings above come from a trial without one. `@NullMarked` would need
  a `package-info.java` in each of about 100 packages, which the project does not have, and one more
  check that none is missing. `NullAway:JSpecifyMode` is on, so type arguments are checked too.
- **Test code and test fixtures too**, with the same severity, and `NullAway:HandleTestAssertionLibraries`
  on for them, so `assertThat(x).isNotNull()` counts as a null check. A null in a test is expressed by
  the first of these that fits:
  1. a helper, fake or builder that takes or holds null: its parameter or field is `@Nullable`;
  2. a value that may be null and is read: `assertThat(x).isNotNull()` first, or `Objects.requireNonNull`;
  3. a collaborator the test does not need: a fake or a mock instead of `null`;
  4. a null that production code must reject or tolerate although its signature forbids it:
     `@SuppressWarnings("NullAway")` on that test method, with the reason, as for Checkstyle.

  No signature in main code becomes `@Nullable` for a test's convenience.
- **Generated code (`build/generated/`, MapStruct) is excluded.** So nothing checks that a nullable
  source property is mapped to a nullable target one: both sides are annotated by hand.
- **JPA entities**: NullAway does not report their unset fields. The field and accessors of a
  nullable column are `@Nullable` (plan 4), taken from the migrations.
- **Error Prone's own checks**: those of severity error stay on, in main and test code; there is one
  finding, in `AnalysisEventService`, and none in the tests. Its warnings are off and stay with #11.
- **Modules are converted one at a time, main code before tests.** NullAway is an error everywhere
  except in two sets of module paths in the convention plugin, one for main code and one for tests and
  test fixtures, which start with every module that has findings. Each module leaves a set once that
  part of it is converted; plan 5 empties and deletes both. No module stays exempt.
- **What gets `@Nullable`**: what the migrations (a column without `NOT NULL`), the comments and the
  callers show can be null. A null check alone is no proof (`Role.description` is never null); one
  whose behaviour a test pins down is (`ReportKeyService.isValidTicker(null)`).
- **Null stays null.** This plan annotates what is null today and fixes real gaps. Turning nulls into
  `Optional` or empty collections is #347. Where a comment on a model says only "may be null", the
  annotation replaces it; a comment that says when or why stays.

## Work packages

### WP1: Error Prone and NullAway in the build

- **Status**: done
- **Depends on**: none
- **Files**: `gradle/libs.versions.toml`, `build-logic/build.gradle.kts`,
  `build-logic/src/main/kotlin/tradinganalysisplatform.java-library.gradle.kts`,
  `AnalysisEventService` in `domain/analysis/core`
- **Steps**:
  - [x] Configure both as decided above, with the two sets of modules not converted yet
- **Tests**: `mise run build` passes; a deliberate dereference of a `@Nullable` value in
  `library:persistence` fails `mise run check`; it is not committed

### WP2: library:mapper

- **Status**: done
- **Depends on**: WP1
- **Files**: `OptionalInstantToInstantMapper`, `OptionalIntToIntegerMapper`, the convention plugin
- **Steps**:
  - [x] Annotate, and take the module out of the set for main code
- **Tests**: the module's existing tests

### WP3: Analysis core, models and ports

- **Status**: done
- **Depends on**: WP1
- **Files**: in `domain/analysis/core`: `Analysis`, `AnalysisFilter`, `ExternalAnalysis`, `RunEvent`,
  `RunStats`, `RegisterExternalAnalysisPort`
- **Steps**:
  - [x] Annotate
- **Tests**: none of its own; WP4 compiles against it

### WP4: Analysis core, services

- **Status**: done
- **Depends on**: WP3
- **Files**: in `domain/analysis/core`: `AnalysisService`, `AnalysisTransitionService`,
  `ExternalAnalysisService`, `ExternalAnalysisValidationService`; the convention plugin
- **Steps**:
  - [x] Fix the findings, and take the module out of the set for main code
- **Tests**: the module's existing tests; a new one for each finding that turns out to be a real bug

### WP5: Identity core

- **Status**: done
- **Depends on**: WP1
- **Files**: in `domain/identity/core`: `User`, `Role`, `ManageUsersPort`, `ManageRolesPort`,
  `AuthenticationService`, `RoleManagementService`, `UserManagementService`; the convention plugin
- **Steps**:
  - [x] Annotate, fix the findings, and take the module out of the set for main code
- **Tests**: the module's existing tests

### WP6: Settings core

- **Status**: done
- **Depends on**: WP1
- **Files**: in `domain/settings/core`: `Preset`, `AnalysisDefaults`, `ManagePresetsPort`,
  `PresetRepositoryPort`, `PresetService`, `SecretsService`, `PresetServiceTest`; the convention plugin
- **Steps**:
  - [x] Annotate, fix the findings, and take the module out of both sets
- **Tests**: the module's existing tests

### WP7: Report core

- **Status**: done
- **Depends on**: WP1
- **Files**: in `domain/report/core`: `RunHistoryEntry`, `Report`, `ReportService`,
  `ReportKeyService`, `DataDirWatchService`, `DataDirWatchServiceTest`, `PriceHistoryServiceTest`; the convention plugin
- **Steps**:
  - [x] Annotate, fix the findings, and take the module out of both sets
- **Tests**: the module's existing tests

### WP8: Catalog core

- **Status**: done
- **Depends on**: WP1
- **Files**: in `domain/catalog/core`: `Provider`, `CatalogUnavailableException` (its cause is
  optional), `CatalogService`; the convention plugin
- **Steps**:
  - [x] Annotate, fix the findings, and take the module out of both sets
- **Tests**: the module's existing tests

### WP9: Tests and fixtures of the libraries

- **Status**: done
- **Depends on**: WP2
- **Files**: in `library/persistence`, the fixtures `ColumnTypeCheck`, `DatabaseNamingCheck`,
  `DomainMigrationIsolationCheck`, `MutableTestClock`,
  `TestcontainersLifecycleContextCustomizerFactory`; in `library/mapper`: `SharedMapperConfigTest`; the convention plugin
- **Steps**:
  - [x] Fix the findings, and take both modules out of the set for tests
- **Tests**: both modules' tests; a deliberate dereference of a `@Nullable` value in a fixture and in a test each
  fail the build; they are not committed

### WP10: Analysis core, fixtures and shared fakes

- **Status**: done
- **Depends on**: WP4
- **Files**: in `domain/analysis/core`: `TestAnalyses` (fixture), `Fakes`, `AnalysisServiceTest`,
  `AnalysisLogServiceTest`
- **Steps**:
  - [x] Annotate the helpers, and fix the findings in these files
- **Tests**: the module's tests

### WP11: Analysis core, other tests

- **Status**: done
- **Depends on**: WP10
- **Files**: in `domain/analysis/core`: `AnalysisAccessServiceTest`, `AnalysisAssignUnownedTest`,
  `AnalysisTransitionServiceTest`, `AnalysisVisibilityServiceTest`, `AnalysisEventServiceTest`,
  `ExternalAnalysisServiceTest`, `ExternalAnalysisValidationServiceTest`; the convention plugin
- **Steps**:
  - [x] Fix the findings, and take the module out of the set for tests
- **Tests**: the module's tests

### WP12: Identity core, fakes and user tests

- **Status**: done
- **Depends on**: WP5
- **Files**: in `domain/identity/core`: `InMemoryUserRepository`, `InMemoryRoleRepository`,
  `UserManagementServiceTest`, `UserManagementLimitsTest`, `UserChangeServiceTest`,
  `UserDirectoryServiceTest`, `UserLockServiceTest`
- **Steps**:
  - [x] Annotate the fakes and helpers, and fix the findings in these files
- **Tests**: the module's tests

### WP13: Identity core, other tests

- **Status**: done
- **Depends on**: WP12
- **Files**: in `domain/identity/core`: `AuthenticationServiceTest`, `FirstAdminServiceTest`,
  `LoginLockoutServiceTest`, `PasswordChangeServiceTest`, `PasswordPolicyServiceTest`,
  `RoleManagementServiceTest`; the convention plugin
- **Steps**:
  - [x] Fix the findings, and take the module out of the set for tests
- **Tests**: the module's tests

## Tests

Each work package's tests, and `mise run build` at the end. CI needs no new job: both tools run in
the compilation.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/coding-convention/repository-null-safety.md` | Backend section: the default, where `@Nullable` goes, how a null in a test is expressed, what is not checked (generated mappers, unset fields of entities), how to fix or suppress a finding, the decisions above, the modules still to come |
| Text | `docs/coding-convention/README.md` "How the conventions are enforced" | Error Prone and NullAway |
| Text | `docs/coding-convention/backend-java-checkstyle.md` "Imports" | Link the null-safety document where it names JSpecify |
| Text | `docs/coding-convention/repository-dependency-hygiene.md` "Exceptions" | JSpecify, permitted as unused in the convention plugin |
| Text | `docs/ci-and-releases.md` job table, *Backend and frontend* | Error Prone and NullAway in the build |
| Text | `CLAUDE.md` "Rules that the build checks" | Null safety, with the link to the document |

No screenshots: nothing in the UI changes.

## Out of scope

- Adapters and orchestration, with their tests: plan 4 of 5. The BFF and the tests of `:backend`: plan 5 of 5.
- Error Prone's warnings: #11.
- No logic on null, collections and `Optional` never null: #347, on top of these annotations.
