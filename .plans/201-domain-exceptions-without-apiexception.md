# Plan: Answer domain exceptions without the ApiException step

- **Issue**: #201 (Answer domain exceptions in DomainExceptionHandler without the ApiException step)
- **Plan**: 1 of 1 for this issue; depends on: none
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

`DomainExceptionHandler` answers a domain exception with a response built straight from it: each
domain's mapper returns the status and the `ApiErrorDto`, and no `ApiException` is created on the
way. The HTTP answers (status, `errorCode`, `message`, `params`) stay exactly the same.
`ApiException` remains for the web-only errors a delegate throws.

## Affected parts and their conventions

- Backend BFF (`:backend:bff:impl`, `:backend:bff:api`) and `ArchitectureTest` (`:backend`):
  [backend-java-package-structure.md](../docs/coding-convention/backend-java-package-structure.md),
  [backend-java-rest-api.md](../docs/coding-convention/backend-java-rest-api.md#errors),
  [backend-java-checkstyle.md](../docs/coding-convention/backend-java-checkstyle.md).

## Design

- **The mappers return `ResponseEntity<ApiErrorDto>`.** That is the status and the body in one
  value, which is what the handler method returns, and keeps one `map` method per mapper
  (`mapper_methods_are_named_map`, `mappers_are_named_after_their_mapping`). They are renamed after
  the new target, in `bff.delegate.impl.mapper.error`, still MapStruct interfaces with one `default`
  method and `config = SharedMapperConfig.class`:
  - `AnalysisExceptionToApiExceptionMapper` → `AnalysisExceptionToResponseEntityMapper`
  - `CatalogExceptionToApiExceptionMapper` → `CatalogUnavailableExceptionToResponseEntityMapper`
    (named after its real source type)
  - `IdentityExceptionToApiExceptionMapper` → `IdentityExceptionToResponseEntityMapper`
  - `SettingsExceptionToApiExceptionMapper` → `SettingsExceptionToResponseEntityMapper`

  The status switch and the error-code logic (the `analysis_` prefix, the identity `500` case) move
  unchanged, together with their existing comments; only the last line builds
  `ResponseEntity.status(status).body(new ApiErrorDto(code, source.getMessage(), source.params()))`
  instead of an `ApiException`.
- **`DomainExceptionHandler`** no longer injects `ApiExceptionHandler`; each `@ExceptionHandler`
  method returns its mapper's result.
- **`ApiExceptionHandler.response(ApiException)`** loses its only outside caller: inline it into
  `handleApiException` and remove the public method.
- **ArchUnit**: `exception_mappers_live_in_mapper_error` matches names ending in
  `ExceptionToResponseEntityMapper`, `mapper_error_holds_only_exception_mappers` matches
  `.*ExceptionToResponseEntityMapper(Impl)?`, `exception_mappers_are_used_only_by_exception_handlers`
  keeps its packages and its reason. `areHandWrittenMappers` already exempts the package and does not
  change.

## Work packages

### WP1: Mappers and handlers build the response

- **Status**: open
- **Depends on**: none
- **Files**: in `artifact/backend/bff/impl/src/main/java/tr/girgin/backend/trading/analysis/platform/bff/delegate/impl/`:
  the four `mapper/error/*ExceptionToApiExceptionMapper.java` (renamed as in "Design"),
  `error/DomainExceptionHandler.java`; `artifact/backend/bff/impl/src/test/java/.../bff/delegate/impl/error/DomainExceptionHandlerTest.java`;
  `artifact/backend/bff/api/src/main/java/.../bff/controller/api/error/ApiExceptionHandler.java`
- **Steps**:
  - [ ] Rename with `git mv` so the history follows the files.
- **Tests**: `DomainExceptionHandlerTest` builds the handler from the new `*Impl` mappers; its four
  assertions stay unchanged.

### WP2: Mapper tests

- **Status**: open
- **Depends on**: WP1
- **Files**: in `artifact/backend/bff/impl/src/test/java/.../bff/delegate/impl/mapper/error/`: the four
  `*ExceptionToApiExceptionMapperTest.java`, renamed after their mapper
- **Steps**:
  - [ ] Each existing case asserts `getStatusCode()` and the body's `errorCode()` / `params()`
    instead of the `ApiException`'s fields; the cases themselves stay.
- **Tests**: the four renamed tests, same cases as today.

### WP3: Architecture rules

- **Status**: open
- **Depends on**: WP1
- **Files**: `artifact/backend/src/test/java/tr/girgin/backend/trading/analysis/platform/ArchitectureTest.java`
- **Tests**: `ArchitectureTest` passes with the renamed mappers.

## Tests

The issue's "done when": the existing `*IntegrationTest`s in `artifact/backend/src/test` that
assert error answers (e.g. `AnalysesApiIntegrationTest`, `UsersApiIntegrationTest`,
`RolesApiIntegrationTest`, `PresetsApiIntegrationTest`, `AnalysisSharingIntegrationTest`) pass with
no change to their assertions (`mise run build`).

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/coding-convention/backend-java-rest-api.md` "Errors" | The table's mapping column names `*ExceptionToResponseEntityMapper`, which builds the status and `ApiErrorDto`; no `ApiException` on the domain path |
| Text | `docs/coding-convention/backend-java-package-structure.md` | The `mapper/error/` line of "Package layout" and the `*ExceptionToApiExceptionMapper` row of "Where each class kind goes" use the new name |
| Text | `.claude/skills/plan-from-issue/SKILL.md` "REST endpoints" bullet | `*ExceptionToApiExceptionMapper` → `*ExceptionToResponseEntityMapper` |

No screenshot: nothing visible changes.

## Out of scope

- `ApiException` and the delegates that throw it: they stay, as the issue says.
- Old plans in `.plans/` that name the former mappers: they record past work and are not updated.

## Open questions

- The issue suggests "mappers that return the status and the `ApiErrorDto`". This plan uses one
  mapper per domain returning `ResponseEntity<ApiErrorDto>`. The alternative is two mappers per
  domain (`AnalysisErrorToHttpStatusMapper` and `AnalysisExceptionToApiErrorDtoMapper`, eight types
  in all, the catalog one without an error enum), which keeps Spring's `ResponseEntity` out of the
  mappers but splits the status from the error code it belongs to. Is `ResponseEntity` in a mapper
  acceptable?
