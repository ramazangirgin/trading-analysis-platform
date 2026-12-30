# Plan: NullAway in the BFF, no module exempt

- **Issue**: #352 (Null safety checked at build time: Java (NullAway), TypeScript and Python)
- **Plan**: 5 of 5 for this issue; depends on: 352-null-safety-backend-adapters
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

A possible `null` dereference is a compile error in every backend module, new ones included, in main
code, tests and test fixtures. With
plans 1 and 2, the issue's "done when" then holds for all three parts.

## Affected parts and their conventions

- Backend: [package structure](../docs/coding-convention/backend-java-package-structure.md),
  [REST endpoints](../docs/coding-convention/backend-java-rest-api.md)
- Whole repository: `docs/coding-convention/repository-null-safety.md` (from plans 1 and 3),
  [code comments](../docs/coding-convention/repository-code-comments.md)

## Design

The rules, for tests too, and the build setup are those of plan 3. New decisions:

- **`ApiErrorDto.message` is `@Nullable`**, because `Throwable.getMessage()` is. That settles the
  findings in the four exception mappers and `ApiExceptionHandler`; the UI already falls back to the
  status text (`shared/api/client.ts`).
- **Request DTOs**: a component that validation does not require is `@Nullable`; an `Optional` one is
  not. An optional `@RequestParam` is `@Nullable` in the controller and the delegate interface.
- **Response DTOs** are `@Nullable` where the domain model or view they are mapped from is.
  `artifact/frontend/src/shared/api/types.ts` lists the nullable fields by hand; where it differs
  (`Role.description`, which is never null), it is corrected.
- **The JSON does not change**: no endpoint gets another status, type or field. springdoc may read
  `@Nullable` and describe the fields differently, which would show in the generated API types.

- **`:backend`'s integration tests** have 201 findings, nearly all from `TestSession.send(..., null)`
  for a request without a body. Its `body` parameter becomes `@Nullable`, which settles them without
  touching the calls.

## Work packages

### WP1: BFF API, analysis and catalog DTOs

- **Status**: open
- **Depends on**: none
- **Files**: in `bff/api`: `AnalysisDto`, `AnalysisOwnerDto`, `AnalysisPreviewSummaryDto`,
  `AnalysisReportDto`, `RunStatsDto`, `CatalogDto`, `StartAnalysisRequest`, `ChangeVisibilityRequest`
- **Steps**:
  - [ ] Annotate
- **Tests**: none of its own; the integration tests of `:backend` cover the JSON

### WP2: BFF API, user and settings DTOs

- **Status**: open
- **Depends on**: none
- **Files**: in `bff/api`: `UserDto`, `RoleDto`, `AnalysisLimitsDto`, `AnalysisDefaultsDto`,
  `PresetDto`, `PresetOwnerDto`, `PresetValuesDto`, `SecretStatusDto`
- **Steps**:
  - [ ] Annotate
- **Tests**: as WP1

### WP3: BFF API, user and settings requests

- **Status**: open
- **Depends on**: none
- **Files**: in `bff/api`: `CreateUserRequest`, `CreatedUserDto`, `OneTimePasswordDto`,
  `ResetPasswordRequest`, `UpdateUserRequest`, `UpdateRoleRequest`, `SaveAnalysisDefaultsRequest`, `SavePresetRequest`
- **Steps**:
  - [ ] Annotate
- **Tests**: as WP1

### WP4: BFF API, controllers and errors

- **Status**: open
- **Depends on**: WP1, WP2, WP3
- **Files**: in `bff/api`: `AnalysesApiController`, `SettingsApiController` and their delegate
  interfaces, `ApiErrorDto`, `ApiExceptionHandler`, `SpaWebConfig`; the convention plugin
- **Steps**:
  - [ ] Annotate, fix the findings, and take the module out of both sets (it has no tests)
- **Tests**: the integration tests of `:backend`

### WP5: BFF implementation

- **Status**: open
- **Depends on**: WP4
- **Files**: in `bff/impl`: `UsersApiDelegateImpl`, `AnalysesApiDelegateImpl`, `CurrentUser`,
  `PasswordChangeRequiredFilter`, `RoleAuthoritiesRefreshFilter`, `UserSessions`,
  `PresetToPresetDtoMapper`; the convention plugin
- **Steps**:
  - [ ] Annotate, fix the findings, and delete the set for main code, which is empty now
- **Tests**: the module's existing tests; a deliberate dereference of a `@Nullable` value fails
  `mise run check` in this module; it is not committed

### WP6: BFF implementation, mapper tests

- **Status**: open
- **Depends on**: WP5
- **Files**: in `bff/impl`: `AnalysisExceptionToResponseEntityMapperTest`,
  `CatalogUnavailableExceptionToResponseEntityMapperTest`, `IdentityExceptionToResponseEntityMapperTest`,
  `SettingsExceptionToResponseEntityMapperTest`, `AnalysisViewToAnalysisDtoMapperTest`,
  `AnalysisPreviewToAnalysisPreviewDtoMapperTest`, `PresetToPresetDtoMapperTest`, `ReportToAnalysisReportDtoMapperTest`
- **Steps**:
  - [ ] Fix the findings in these files
- **Tests**: the module's tests

### WP7: BFF implementation, security tests

- **Status**: open
- **Depends on**: WP6
- **Files**: in `bff/impl`: `ExpiredSessionStrategyTest`, `PublicRateLimitFilterTest`,
  `RequiresPermissionAuthorizationManagerTest`, `RoleAuthoritiesRefreshFilterTest`, `UserSessionsTest`; the convention plugin
- **Steps**:
  - [ ] Fix the findings, and take the module out of the set for tests
- **Tests**: the module's tests

### WP8: `:backend`, test support

- **Status**: open
- **Depends on**: WP5
- **Files**: in the tests of `:backend`: `TestSession`, `TestUsers`, `UsersApiTestBase`, `TestPlatformHome`,
  `MapperConditions`, `SampleEntity`, `JpaSampleRepositoryAdapter`
- **Steps**:
  - [ ] Annotate the helpers, and fix the findings in these files
- **Tests**: the module's tests, and the ArchUnit rules still fail on their sample classes

### WP9: `:backend`, analysis and preset tests

- **Status**: open
- **Depends on**: WP8
- **Files**: in the tests of `:backend`: `AnalysesApiIntegrationTest`, `AnalysisDefaultsApiIntegrationTest`,
  `AnalysisSharingIntegrationTest`, `AnalysisStartDefaultsIntegrationTest`, `PartialPreviewIntegrationTest`,
  `PresetOwnershipIntegrationTest`, `PresetsApiIntegrationTest`
- **Steps**:
  - [ ] Fix the findings that WP8 leaves in these files
- **Tests**: the module's tests

### WP10: `:backend`, login and user tests, no module exempt

- **Status**: open
- **Depends on**: WP7, WP9
- **Files**: in the tests of `:backend`: `AuthApiIntegrationTest`, `EndpointPermissionsIntegrationTest`,
  `PasswordChangeIntegrationTest`, `UserLifecycleIntegrationTest`; the convention plugin
- **Steps**:
  - [ ] Fix the findings that WP8 leaves in these files
  - [ ] Delete the set for tests, which is empty now, so every source set of every module is checked
- **Tests**: the module's tests; a deliberate dereference of a `@Nullable` value in a test of `:backend` fails
  `mise run check`; it is not committed

### WP11: API types

- **Status**: open
- **Depends on**: WP10
- **Files**: `artifact/frontend/openapi.json`, `artifact/frontend/src/shared/api/schema.d.ts`,
  `artifact/frontend/src/shared/api/types.ts`
- **Steps**:
  - [ ] Manual, in the session: run `mise run api-types` against the backend on a throwaway PostgreSQL,
    and commit the result if it differs; `types.ts` changes only where it no longer compiles or was wrong
- **Tests**: `mise run check`

## Tests

Each work package's tests, then `mise run build` and `mise run e2e`.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/coding-convention/repository-null-safety.md` | Remove the list of modules still to come: main code, tests and test fixtures of every module are checked; add the rules for DTOs and request parameters |
| Text | `docs/coding-convention/backend-java-rest-api.md` | Optional request fields, parameters and response fields are `@Nullable`, with the link |

No screenshots: nothing in the UI changes.

## Out of scope

- Generating which API fields may be null, instead of the list in `shared/api/types.ts`: an issue of its own.
- Error Prone's warnings (#11), and replacing nulls with `Optional` or empty collections (#347).
