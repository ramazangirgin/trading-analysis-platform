# Plan: NullAway in the backend, domain cores and libraries first

- **Issue**: #352 (Null safety checked at build time: Java (NullAway), TypeScript and Python)
- **Plan**: 3 of 5 for this issue; depends on: 352-null-safety-ta-runner (its convention document)
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

Error Prone and NullAway run in every backend compilation. In the five domain cores, the two
libraries and the application module, dereferencing or passing on a possible `null` is a compile
error, and the signatures say with `@Nullable` where `null` is allowed. The other modules follow in plans 4 and 5.

## Affected parts and their conventions

- Backend: [package structure](../docs/coding-convention/backend-java-package-structure.md),
  [Checkstyle](../docs/coding-convention/backend-java-checkstyle.md),
  [persistence](../docs/coding-convention/backend-java-persistence.md)
- Build: [dependency hygiene](../docs/coding-convention/repository-dependency-hygiene.md)
- Whole repository: [changing a convention](../docs/coding-convention/README.md#changing-a-convention),
  [code comments](../docs/coding-convention/repository-code-comments.md)

## Design

The setup was tried on the whole backend: it compiles on Java 25 and passes the dependency analysis.
NullAway reports 123 findings in main code; annotating the central models alone brings that to about 100.

- **All of it is in the convention plugin** `tradinganalysisplatform.java-library`, with
  `net.ltgt.errorprone` 5.2.0, Error Prone 2.53.0 and NullAway 0.14.4 in the version catalog (Error
  Prone 2.54.0 is only 16 days old and was not tried). JSpecify's version comes from Spring Boot's BOM.
  The plugin adds `org.jspecify:jspecify` to every module and permits it as unused, like the test starter.
- **`NullAway:AnnotatedPackages=tr.girgin.backend` instead of `@NullMarked`.** Everything of ours is
  non-null unless marked `@Nullable`, so a new package cannot be forgotten. `@NullMarked` would need
  a `package-info.java` in each of about 100 packages, which the project does not have, and one more
  check that none is missing. `NullAway:JSpecifyMode` is on, so type arguments are checked too.
- **Main code only.** Tests pass `null` on purpose in 582 places, and a `NullPointerException` there
  already fails the build.
- **Generated code (`build/generated/`, MapStruct) is excluded.** So nothing checks that a nullable
  source property is mapped to a nullable target one: both sides are annotated by hand.
- **JPA entities**: NullAway does not report their unset fields. The field and accessors of a
  nullable column are `@Nullable` (plan 4), taken from the migrations.
- **Error Prone's own checks**: those of severity error stay on, in main and test code; there is one
  finding, in `AnalysisEventService`. Its warnings are off and stay with #11.
- **Modules are converted one at a time.** NullAway is an error everywhere except in a set of module
  paths in the convention plugin, which starts with every module that has findings. Each package
  below removes its module from the set; plan 5 empties and deletes it.
- **What gets `@Nullable`**: what the migrations (a column without `NOT NULL`), the comments and the
  callers show can be null. A null check alone is no proof (`Role.description` is never null).
- **Null stays null.** This plan annotates what is null today and fixes real gaps. Turning nulls into
  `Optional` or empty collections is #347. Where a comment on a model says only "may be null", the
  annotation replaces it; a comment that says when or why stays.

## Work packages

### WP1: Error Prone and NullAway in the build

- **Status**: open
- **Depends on**: none
- **Files**: `gradle/libs.versions.toml`, `build-logic/build.gradle.kts`,
  `build-logic/src/main/kotlin/tradinganalysisplatform.java-library.gradle.kts`,
  `AnalysisEventService` in `domain/analysis/core`
- **Steps**:
  - [ ] Configure both as decided above, with the set of modules not converted yet
- **Tests**: `mise run build` passes; a deliberate dereference of a `@Nullable` value in
  `library:persistence` fails `mise run check`; it is not committed

### WP2: library:mapper

- **Status**: open
- **Depends on**: WP1
- **Files**: `OptionalInstantToInstantMapper`, `OptionalIntToIntegerMapper`, the convention plugin
- **Steps**:
  - [ ] Annotate, and take the module out of the set
- **Tests**: the module's existing tests

### WP3: Analysis core, models and ports

- **Status**: open
- **Depends on**: WP1
- **Files**: in `domain/analysis/core`: `Analysis`, `AnalysisFilter`, `ExternalAnalysis`, `RunEvent`,
  `RunStats`, `RegisterExternalAnalysisPort`
- **Steps**:
  - [ ] Annotate
- **Tests**: none of its own; WP4 compiles against it

### WP4: Analysis core, services

- **Status**: open
- **Depends on**: WP3
- **Files**: in `domain/analysis/core`: `AnalysisService`, `AnalysisTransitionService`,
  `ExternalAnalysisService`, `ExternalAnalysisValidationService`; the convention plugin
- **Steps**:
  - [ ] Fix the findings, and take the module out of the set
- **Tests**: the module's existing tests; a new one for each finding that turns out to be a real bug

### WP5: Identity core

- **Status**: open
- **Depends on**: WP1
- **Files**: in `domain/identity/core`: `User`, `Role`, `ManageUsersPort`, `ManageRolesPort`,
  `AuthenticationService`, `RoleManagementService`, `UserManagementService`; the convention plugin
- **Steps**:
  - [ ] Annotate, fix the findings, and take the module out of the set
- **Tests**: the module's existing tests

### WP6: Settings core

- **Status**: open
- **Depends on**: WP1
- **Files**: in `domain/settings/core`: `Preset`, `AnalysisDefaults`, `ManagePresetsPort`,
  `PresetRepositoryPort`, `PresetService`, `SecretsService`; the convention plugin
- **Steps**:
  - [ ] Annotate, fix the findings, and take the module out of the set
- **Tests**: the module's existing tests

### WP7: Report core

- **Status**: open
- **Depends on**: WP1
- **Files**: in `domain/report/core`: `RunHistoryEntry`, `Report`, `ReportService`,
  `ReportKeyService`, `DataDirWatchService`; the convention plugin
- **Steps**:
  - [ ] Annotate, fix the findings, and take the module out of the set
- **Tests**: the module's existing tests

### WP8: Catalog core

- **Status**: open
- **Depends on**: WP1
- **Files**: in `domain/catalog/core`: `Provider`, `CatalogUnavailableException` (its cause is
  optional), `CatalogService`; the convention plugin
- **Steps**:
  - [ ] Annotate, fix the findings, and take the module out of the set
- **Tests**: the module's existing tests

## Tests

Each work package's tests, and `mise run build` at the end. CI needs no new job: both tools run in
the compilation.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/coding-convention/repository-null-safety.md` | Backend section: the default, where `@Nullable` goes, what is not checked (tests, generated mappers, entities), how to fix or suppress a finding, the decisions above, the modules still to come |
| Text | `docs/coding-convention/README.md` "How the conventions are enforced" | Error Prone and NullAway |
| Text | `docs/coding-convention/backend-java-checkstyle.md` "Imports" | Link the null-safety document where it names JSpecify |
| Text | `docs/coding-convention/repository-dependency-hygiene.md` "Exceptions" | JSpecify, permitted as unused in the convention plugin |
| Text | `docs/ci-and-releases.md` job table, *Backend and frontend* | Error Prone and NullAway in the build |
| Text | `CLAUDE.md` "Rules that the build checks" | Null safety, with the link to the document |

No screenshots: nothing in the UI changes.

## Out of scope

- Adapters and orchestration: plan 4 of 5. The BFF: plan 5 of 5.
- Error Prone's warnings: #11.
- No logic on null, collections and `Optional` never null: #347, on top of these annotations.
