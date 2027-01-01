# Plan: Daily, weekly and monthly analysis quota

- **Issue**: #191 (Analysis credits: a daily, weekly and monthly limit per user, set by an admin)
- **Plan**: 2 of 2 for this issue; depends on: `191-user-analysis-limits`
- **Version bump**: major (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

A user without `analysis:unlimited` can start only as many analyses per day, week and month as their
limits allow, reruns included. The New analysis page shows what is left and disables **Start
analysis** when a window is full; a refused start or rerun answers 429 with the time of the reset.

## Affected parts and their conventions

- Backend: [package structure](../docs/coding-convention/backend-java-package-structure.md),
  [persistence](../docs/coding-convention/backend-java-persistence.md#no-behaviour-in-the-persistence-layer),
  [REST endpoints](../docs/coding-convention/backend-java-rest-api.md),
  [Checkstyle](../docs/coding-convention/backend-java-checkstyle.md)
- Frontend: [folder structure](../docs/coding-convention/frontend-folder-structure.md)

## Design

- **Types** (analysis `core.model`): `RunQuota(int day, int week, int month)`, `QuotaWindow`
  (`DAY`, `WEEK`, `MONTH`) and `QuotaWindowUsage(QuotaWindow window, long used, int limit,
  Instant resetsAt)`. "Unlimited" is an empty `Optional<RunQuota>`.
- **`AnalysisQuotaService`** (analysis `core.service`) holds the rules: which runs count and where the
  windows start in the configured zone. It implements the inbound port `GetAnalysisQuotaPort`
  (`List<QuotaWindowUsage> usage(OwnerId, RunQuota)`) and gives `AnalysisService` the check.
- **Zone**: `platform.analysis.quota.zone` (default `UTC`; an unknown zone fails the start) is bound as
  a `ZoneId` by `QuotaZoneProperties` in a new analysis `core.config` package. It shares the prefix,
  not the record, with identity's `AnalysisQuotaProperties`: domains are independent.
- **`runner_error` counts**, also when the cause is not the user's, such as a missing or rejected
  provider key: such a run can have used the LLM budget, and an admin can raise the user's limits.
  Decided by the developer.
- **Major version**: every existing ANALYST is limited from this release on, and API clients get a
  new 429 on start and rerun. Decided by the developer; the upgrade note tells operators what to do.
- **Query**: the issue's `countCharged` would put the counting rule into the adapter. Instead
  `AnalysisRepositoryPort` gets `findCreationTimes(OwnerId owner, AnalysisSource source,
  Set<AnalysisErrorCode> excludedErrorCodes, Instant from)`, a JPQL query, and the service passes the rule in
  and counts per window. `from` is the earlier of the week's and the month's start, because a week
  can begin in the previous month. A run without an error code must match too (`NOT IN` alone drops
  `NULL`). The existing index on `OWNER_ID` is enough; the query needs no migration.
- **Error codes are an enum**: `AnalysisErrorCode` (`core.model`: `RUNNER_ERROR`, `RUNNER_DIED`,
  `RUNNER_START_FAILED`, `PLATFORM_RESTARTED` and `INCOMPLETE_REPORT`, which an import of report files
  without a decision writes) replaces the strings. `ERROR_CODE` becomes the PostgreSQL enum
  `"ANALYSIS"."ANALYSIS_ERROR_CODE"` (migration `V7`, which converts the stored lower-case values).
  The API's `errorCode` is `AnalysisErrorCodeEnumDto`, serialised to the lower-case name, so the
  frontend gets the value set as a type
  ([shared types](../docs/coding-convention/repository-shared-types.md)); the events' `error_code`
  stays lower-case too. The JSON values do not change. Asked for by the developer.
- **Check**: `StartAnalysisPort.start` and `RerunAnalysisPort.rerun` take an `Optional<RunQuota>`.
  `AnalysisService` checks it inside its `lock`, after `ensureNotActive` and before the insert, with
  the new analysis's `createdAt` as "now".
- **A stopped run must count**: a runner that is killed after the stop grace period, or stopped before
  it handles signals, exits without reporting an end, and `onExit` records `runner_died`, which is
  free. So `AnalysisService` remembers, under `lock`, the runs a user asked to stop, and `onExit`
  ends such a run as `STOPPED`.
- **Error**: `AnalysisError.QUOTA_EXCEEDED` with params `window`, `limit`, `used` and `resetsAt`
  (ISO-8601). When several windows are full, it names one with limit `0` first, otherwise the one
  that resets last, so the user can start at the time shown. `AnalysisExceptionToResponseEntityMapper`
  answers 429 `analysis_quota_exceeded`, through `DomainExceptionHandler`.
- **Orchestration**: `GetAnalysisQuotaUseCase` in the new feature `orchestration.analysisquota` turns
  the `EffectiveAnalysisLimits` of identity's `GetAnalysisLimitsPort.effective(UserId)` into an
  `Optional<RunQuota>` (empty when unlimited), taking the `UserId` from the `OwnerId` like
  `ViewAnalysesUseCase`. It gives the usage as
  `model.AnalysisQuota(boolean unlimited, List<QuotaWindowUsage> windows)`, whose list is empty when
  unlimited, never null. `StartAnalysisWithDefaultsUseCase` and a new
  `RerunAnalysisUseCase` in `orchestration.analysisstart` use it. All take `boolean unlimited`, which
  the delegate reads from `CurrentUser.has(ANALYSIS_UNLIMITED)`, like `mayOverrideModels`. The limits
  are read on every start, never from the session.
- **REST**: `GET /api/me/analysis-quota` (`analysis:run`) answers 200 with `AnalysisQuotaDto`
  (`unlimited`, `windows` of `window`, `used`, `limit`, `resetsAt`), in a new `MeApiController` /
  `MeApiDelegate` / `MeApiDelegateImpl`; it has no error of its own. One generated mapper
  with one method is enough: MapStruct maps the nested windows itself. `POST /api/analyses` and
  `…/{id}/rerun` keep their 201 and answer the 429 above.
- **Frontend**: `features/analysis/model/quota.ts` works out what is left per window and which window
  blocks, by the same order as the error. `QuotaNotice.vue` shows "Analyses left: today 1/1, this week
  2/3, this month 7/10", or the reset time, or for a limit of `0` that the user may not start
  analyses; it shows nothing when unlimited. `NewAnalysisPage.vue` disables Start when a window is
  full and loads the quota again after a refused start. If the quota cannot be loaded, Start stays
  enabled, since the backend decides. `useLabels().error` translates `window` and formats `resetsAt`
  for this error code, so **Run again** shows the text without a change to its page.

## Work packages

### WP1: Creation times of a user's runs

- **Status**: done
- **Depends on**: none
- **Files**: `domain/analysis/core/.../outbound/persistence/AnalysisRepositoryPort.java`, `domain/analysis/adapter/.../persistence/AnalysisJpaRepository.java`, `domain/analysis/adapter/.../persistence/JpaAnalysisRepositoryAdapter.java`, `domain/analysis/core/src/test/.../service/Fakes.java`, `domain/analysis/adapter/src/test/.../persistence/JpaAnalysisRepositoryAdapterTest.java`
- **Steps**:
  - [x] Add `findCreationTimes` to the port, the adapter and the fake
- **Tests**: `JpaAnalysisRepositoryAdapterTest`: filters by owner, source, excluded codes and `from`
  (inclusive); a run without an error code is found

### WP2: Error for a used-up quota

- **Status**: done
- **Depends on**: none
- **Files**: `domain/analysis/core/.../exception/AnalysisError.java`, `bff/impl/.../mapper/error/AnalysisExceptionToResponseEntityMapper.java`, `bff/impl/src/test/.../mapper/error/AnalysisExceptionToResponseEntityMapperTest.java`
- **Steps**:
  - [x] Add `QUOTA_EXCEEDED` and its mapping
- **Tests**: the mapper test: 429, the code and the params

### WP3: Windows and usage

- **Status**: done
- **Depends on**: WP1, WP2, WP10
- **Files**: `domain/analysis/core/.../model/RunQuota.java`, `.../core/model/QuotaWindow.java`, `.../core/model/QuotaWindowUsage.java`, `.../core/inbound/GetAnalysisQuotaPort.java`, `.../core/service/AnalysisQuotaService.java`, `.../core/service/AnalysisQuotaServiceTest.java`
- **Steps**:
  - [x] Enable `QuotaZoneProperties` on the service, as `AnalysisLimitsService` does with its own
- **Tests**: `AnalysisQuotaServiceTest` with a test clock: with 1 / 3 / 10 the 2nd run of a day, the
  4th of a week and the 11th of a month are refused, and allowed again after midnight, Monday and the
  1st in the configured zone (one not UTC, one day with a clock change); a week that began in the
  previous month; stopped and `runner_error` runs count, the three platform failures, imports and
  other users' runs do not; which window the error names; limit `0`

### WP4: Check on start and rerun

- **Status**: done
- **Depends on**: WP3
- **Files**: `domain/analysis/core/.../inbound/StartAnalysisPort.java`, `.../core/inbound/RerunAnalysisPort.java`, `.../core/service/AnalysisService.java`, `.../core/service/Fakes.java`, `.../core/service/AnalysisServiceTest.java`, `orchestration/.../analysisstart/StartAnalysisWithDefaultsUseCase.java`, `bff/impl/.../AnalysesApiDelegateImpl.java`, `artifact/backend/src/test/.../TestPlatformHome.java`
- **Steps**:
  - [x] Check the quota under the lock; both callers pass `Optional.empty()` until WP5
  - [x] End a run that was asked to stop as `STOPPED` when its runner exits without a report
  - [x] Mechanical: the other tests that call the two ports pass `Optional.empty()`
  - [x] `TestPlatformHome.register` sets the three default limits to 1000: the integration tests start
    several runs as one ANALYST
- **Tests**: `AnalysisServiceTest`: a refused start inserts and queues nothing; a rerun counts like a
  start; two parallel starts with one credit left give exactly one run; an empty quota never refuses;
  a run that failed to start gives its credit back; a stopped run whose runner exits without a report
  is `STOPPED` and counts

### WP5: Quota of the current user in the use cases

- **Status**: done
- **Depends on**: WP4
- **Files**: `orchestration/.../analysisquota/GetAnalysisQuotaUseCase.java`, `orchestration/.../analysisquota/model/AnalysisQuota.java`, `orchestration/.../analysisstart/RerunAnalysisUseCase.java`, `orchestration/.../analysisstart/StartAnalysisWithDefaultsUseCase.java`, `bff/impl/.../AnalysesApiDelegateImpl.java`, `orchestration/src/test/.../analysisquota/GetAnalysisQuotaUseCaseTest.java`, `orchestration/src/test/.../analysisstart/RerunAnalysisUseCaseTest.java`, `orchestration/src/test/.../analysisstart/StartAnalysisWithDefaultsUseCaseTest.java`
- **Steps**:
  - [x] Pass the effective quota to both ports; the delegate's rerun goes through the new use case
- **Tests**: the three use case tests: effective limits passed on; unlimited reads no limits and has
  no windows

### WP6: GET /api/me/analysis-quota

- **Status**: done
- **Depends on**: WP5
- **Files**: `bff/api/.../MeApiController.java`, `bff/api/.../MeApiDelegate.java`, `bff/api/.../model/AnalysisQuotaDto.java`, `bff/api/.../model/QuotaWindowUsageDto.java`, `bff/api/.../model/QuotaWindowEnumDto.java`, `bff/impl/.../MeApiDelegateImpl.java`, `bff/impl/.../mapper/AnalysisQuotaToAnalysisQuotaDtoMapper.java`, `artifact/backend/src/test/.../AnalysisQuotaIntegrationTest.java`
- **Steps**:
  - [x] Add the endpoint
- **Tests**: `AnalysisQuotaIntegrationTest`, with the production defaults 1 / 3 / 10: a new ANALYST
  starts one run, the 2nd start and a rerun answer 429 with `window` and `resetsAt`, and the endpoint
  shows it; after an admin sets 5 / 20 / 50 the same session starts a 2nd run; back on the default it
  is refused again; ADMIN and a custom role with `analysis:unlimited` are never refused. The class
  must not fail when it runs across midnight UTC. The existing
  `EndpointPermissionsIntegrationTest` covers the permission

### WP7: Quota in the frontend's API and model

- **Status**: done
- **Depends on**: WP6
- **Files**: `artifact/frontend/openapi.json`, `artifact/frontend/src/shared/api/schema.d.ts`, `artifact/frontend/src/shared/api/types.ts`, `artifact/frontend/src/features/analysis/api.ts`, `artifact/frontend/src/features/analysis/api.spec.ts`, `artifact/frontend/src/features/analysis/model/quota.ts`, `artifact/frontend/src/features/analysis/model/quota.spec.ts`
- **Steps**:
  - [x] `mise run api-types`; `analysisApi.getQuota()` and the quota model
- **Tests**: `quota.spec.ts`: left per window, never below 0 (a limit lowered under the use), the
  blocking window, unlimited; `api.spec.ts`: the path

### WP8: Remaining analyses on New analysis

- **Status**: done
- **Depends on**: WP7
- **Files**: `artifact/frontend/src/features/analysis/components/QuotaNotice.vue`, `artifact/frontend/src/features/analysis/index.ts`, `artifact/frontend/src/pages/NewAnalysisPage.vue`, `artifact/frontend/src/shared/composables/useLabels.ts`, `artifact/frontend/src/shared/composables/useLabels.spec.ts`, `artifact/frontend/src/shared/i18n/locales/en.json`, `artifact/frontend/src/shared/i18n/locales/tr.json`
- **Steps**:
  - [x] Notice, disabled Start and the error text
- **Tests**: `useLabels.spec.ts`: the 429's text has the translated window and a formatted time, and
  the text for limit `0`

### WP9: End-to-end test

- **Status**: done
- **Depends on**: WP8
- **Files**: `e2e/tests/quota.e2e.ts`
- **Steps**:
  - [x] Cover the flow below on a user and tickers of its own
- **Tests**: a new ANALYST sees 1/1 left today and starts a run; then Start is disabled with the reset
  time, and **Run again** shows the message; an admin raises the limits on the Users page and the
  analyst can start again. The other tests start at most one run per non-admin user, so the
  production defaults stay in `e2e/start-platform.sh`

### WP10: Zone setting

- **Status**: done
- **Depends on**: none
- **Files**: `domain/analysis/core/.../config/QuotaZoneProperties.java`, `artifact/backend/domain/analysis/core/build.gradle.kts`, `artifact/backend/src/main/resources/application.properties`, `deploy/docker-compose.yml`, `deploy/.env.example`
- **Steps**:
  - [x] Bind the zone and read it from `PLATFORM_ANALYSIS_QUOTA_ZONE`, next to the three default limits
- **Tests**: none of its own (WP3 tests the windows in a zone); `docker compose config` resolves the
  default to `UTC`

### WP11: Error codes as an enum

- **Status**: done
- **Depends on**: WP3
- **Files**: `domain/analysis/core/.../model/AnalysisErrorCode.java`, `.../core/model/Analysis.java`, `.../core/service/AnalysisService.java`, `.../core/service/AnalysisTransitionService.java`, `.../core/service/AnalysisQuotaService.java`, `.../core/outbound/persistence/AnalysisRepositoryPort.java`, `domain/analysis/adapter/.../persistence/entity/AnalysisEntity.java`, `.../persistence/AnalysisJpaRepository.java`, `.../persistence/JpaAnalysisRepositoryAdapter.java`, `.../persistence/migration/V7__store_error_code_as_enum.sql`, `bff/impl/.../mapper/AnalysisViewToAnalysisDtoMapper.java`, `bff/impl/.../mapper/AnalysisErrorCodeToAnalysisErrorCodeEnumDtoMapper.java`, `bff/api/.../model/AnalysisErrorCodeEnumDto.java`, `bff/api/.../model/AnalysisDto.java`, `artifact/frontend/openapi.json`, `artifact/frontend/src/shared/api/schema.d.ts`, `artifact/frontend/src/shared/api/types.ts`, `artifact/frontend/src/shared/composables/useLabels.ts`
- **Steps**:
  - [x] The enum, the migration and the lower-case form at the API and in the events
  - [x] The API's enum mirror, the regenerated API types and their use in the frontend
- **Tests**: `V7AnalysisErrorCodeMigrationTest`: every value written at V6 reads as its constant, no
  code stays none; `JpaAnalysisRepositoryAdapterTest`: every constant can be stored;
  `AnalysisSharingIntegrationTest`: every constant is served as its lower-case name

## Tests

Each work package's tests.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/user-guide.md` section "5. Start an analysis" | The remaining analyses, what counts, when the windows reset, that a rerun counts |
| Text | `docs/user-guide.md` section "3. Log in", the **Limits** paragraph | Remove that the limits are not enforced yet |
| Text | `docs/login-and-backend.md` section "Login" | `GET /api/me/analysis-quota` and its row in the permission table; 429 `analysis_quota_exceeded` with its params on start and rerun; the zone in the table of the default limits; remove "The limits are not enforced yet." |
| Text | `docs/docker-compose.md`, the quick start's sentence on the default limits | Name `PLATFORM_ANALYSIS_QUOTA_ZONE` too |
| Text | `docs/docker-compose.md`, a new section "Upgrading to 6.0.0" (the version the bump gives) above "Upgrading to 5.0.0" | Users without `analysis:unlimited` are limited to 1 / 3 / 10 from now on, runs already started in the current windows included; how to raise the defaults, a user's limits or grant the permission |
| Screenshot | `docs/screenshots/new-analysis-readonly.png` and `docs/screenshots/light/new-analysis-readonly.png`, retaken | The New analysis form of an ANALYST, now with the remaining analyses |

## Out of scope

- Buying or topping up credits, cost budgets (#37), notifications.
- Disabling **Run again** when a window is full: the button shows the 429's message.

## Open questions

None.
