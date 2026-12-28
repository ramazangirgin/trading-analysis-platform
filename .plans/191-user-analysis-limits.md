# Plan: Analysis limits per user, set by an admin

- **Issue**: #191 (Analysis credits: a daily, weekly and monthly limit per user, set by an admin)
- **Plan**: 1 of 2 for this issue; depends on: none
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

An admin sees and sets, on **Admin → Users**, how many analyses a user may start per day, week and
month. A user without limits of their own has the platform's defaults, 1 / 3 / 10, and a user with
the new permission `analysis:unlimited` (ADMIN) has none. The limits are stored and shown; the check
when an analysis starts comes with plan 2, `191-analysis-quota`.

## Affected parts and their conventions

- Backend: [package structure](../docs/coding-convention/backend-java-package-structure.md),
  [persistence](../docs/coding-convention/backend-java-persistence.md),
  [database naming](../docs/coding-convention/backend-database-naming.md),
  [REST endpoints](../docs/coding-convention/backend-java-rest-api.md),
  [Checkstyle](../docs/coding-convention/backend-java-checkstyle.md)
- Permission shared by the layers: [shared types](../docs/coding-convention/repository-shared-types.md#adding-a-value)
- Frontend: [folder structure](../docs/coding-convention/frontend-folder-structure.md)

## Design

- **Permission** `ANALYSIS_UNLIMITED` (`analysis:unlimited`), granted to ADMIN only: `V11` adds the
  enum value, `V12` grants it.
- **`AnalysisLimits`** (identity `core.model`): a record of three `Integer`s `day`, `week`, `month`,
  `null` meaning "platform default". `null` instead of the issue's `OptionalInt`: the same shape
  goes through the embeddable, the PATCH body and the DTO without converters.
- **Columns** `ANALYSIS_LIMIT_DAY`, `ANALYSIS_LIMIT_WEEK`, `ANALYSIS_LIMIT_MONTH` on `USERS`,
  nullable `INTEGER` (`V13`), mapped as one `AnalysisLimitsEmbeddable`. Hibernate reads an embeddable
  whose columns are all `NULL` as `null`, so the mapper to `AnalysisLimits` returns a record of three
  `null`s for it (`nullValueMappingStrategy = RETURN_DEFAULT`): `User.analysisLimits` is never null.
- **No `CHECK` constraint** (the issue asks for `CHECK >= 0`): the naming convention has no name for
  one and its test reports any, and the persistence convention keeps value limits in the core.
- **Defaults** `platform.analysis.quota.default-day` / `-week` / `-month` belong to the identity core,
  because it validates the limits with the defaults filled in and shows the effective ones. The new
  `AnalysisLimitsService` holds them, fails the start unless 0 ≤ day ≤ week ≤ month, and implements
  the inbound port `GetAnalysisLimitsPort` (`EffectiveAnalysisLimits effective(UserId)`), which plan 2
  uses. `EffectiveAnalysisLimits` is a record of three `int`s.
- **Update**: `ManageUsersPort.update` gets `Optional<AnalysisLimits>` before `expectedVersion`. The
  given record replaces all three values. It is refused with the new `IdentityError.INVALID_LIMITS`
  unless 0 ≤ day ≤ week ≤ month with the defaults filled in; params `day`, `week`, `month` hold those
  effective values. Only an update that carries limits is checked, so a role change still works after
  an operator has changed the defaults to something a stored limit no longer fits.
- **`UserAccount`** gets `analysisLimits` (stored) and `effectiveAnalysisLimits`. The effective
  limits ignore the permission: whether a user is unlimited follows from their roles, which the
  Users page already loads with their permissions.
- **REST**: `PATCH /api/users/{id}` still answers 200 with `UserDto` and needs `user:manage`. It
  accepts `analysisLimits: {day, week, month}`; a missing or `null` value inside it means the default,
  and the field itself left out means unchanged. One of `roleIds`, `enabled`, `analysisLimits` is
  required (the delegate's existing `ApiException`). `INVALID_LIMITS` is answered 400
  `invalid_limits` by `IdentityExceptionToResponseEntityMapper` through `DomainExceptionHandler`.
  `UserDto` returns `analysisLimits` and `effectiveAnalysisLimits`, both an `AnalysisLimitsDto`. A
  change of limits ends no session.
- **Users page**: a **Limits** column shows the effective limits as `1 / 3 / 10` with a "Default" tag
  when all three are stored as `null`, or "Unlimited" when one of the user's roles has the permission.
  With `canManage`, a **Limits** row action opens `LimitsDialog.vue`, built like
  `EditRolesDialog.vue` (same `saved` / `stale` events): three number fields, each with a
  "use default" switch.

## Work packages

### WP1: Permission analysis:unlimited

- **Status**: open
- **Depends on**: none
- **Files**: `domain/identity/core/.../model/Permission.java`, `bff/api/.../model/PermissionEnumDto.java`, `.../identity/adapter/persistence/migration/V11__add_analysis_unlimited_permission.sql`, `.../migration/V12__grant_analysis_unlimited_to_admin.sql`, `.../identity/adapter/persistence/JpaIdentityRepositoryTest.java`
- **Steps**:
  - [ ] Add the constant to both enums, and the two migrations
- **Tests**: `JpaIdentityRepositoryTest`: of the built-in roles only ADMIN holds it; the existing
  `RolePermissionsIntegrationTest` proves the key in the API

### WP2: Limits record, embeddable and columns

- **Status**: open
- **Depends on**: none
- **Files**: `domain/identity/core/.../model/AnalysisLimits.java`, `.../identity/adapter/persistence/entity/AnalysisLimitsEmbeddable.java`, `.../persistence/mapper/AnalysisLimitsEmbeddableToAnalysisLimitsMapper.java`, `.../persistence/mapper/AnalysisLimitsToAnalysisLimitsEmbeddableMapper.java`, `.../persistence/migration/V13__add_analysis_limits.sql`, `.../persistence/mapper/AnalysisLimitsEmbeddableToAnalysisLimitsMapperTest.java`
- **Steps**:
  - [ ] Add the types, the mappers and the migration, not yet used by `User`
- **Tests**: the mapper test: a `null` embeddable gives three `null`s, set values are kept

### WP3: Limits on User

- **Status**: open
- **Depends on**: WP1, WP2
- **Files**: `domain/identity/core/.../model/User.java`, `.../core/service/UserChangeService.java`, `.../core/service/LoginLockoutService.java`, `.../core/service/FirstAdminService.java`, `.../core/service/UserManagementService.java`, `.../adapter/persistence/entity/UserEntity.java`, `.../adapter/persistence/mapper/UserEntityToUserMapper.java`, `.../adapter/persistence/mapper/UserToUserEntityMapper.java`
- **Steps**:
  - [ ] Add `analysisLimits` to `User`; every transition carries it, a new user and the first admin
    get three `null`s, and `UserChangeService` gets `withAnalysisLimits`
  - [ ] Mechanical: every `new User(...)` in the tests of `:backend:domain:identity:core`,
    `:backend:domain:identity:adapter` and `:backend` passes limits; the copy helpers carry the
    user's own. These files come on top of the eight above, since nothing compiles without them
- **Tests**: `JpaIdentityRepositoryTest`: limits round-trip as set, as partly `null` and as all
  `null`, on insert and on an update of a stored user; `UserChangeServiceTest`: `withAnalysisLimits`
  changes nothing else and the other transitions keep the limits

### WP4: Defaults and effective limits

- **Status**: open
- **Depends on**: WP3
- **Files**: `domain/identity/core/.../model/EffectiveAnalysisLimits.java`, `.../core/inbound/GetAnalysisLimitsPort.java`, `.../core/service/AnalysisLimitsService.java`, `.../core/exception/IdentityError.java`, `bff/impl/.../mapper/error/IdentityExceptionToResponseEntityMapper.java`, `artifact/backend/src/main/resources/application.properties`, `.../core/service/AnalysisLimitsServiceTest.java`, `bff/impl/.../mapper/error/IdentityExceptionToResponseEntityMapperTest.java`
- **Steps**:
  - [ ] Read the settings from `PLATFORM_ANALYSIS_QUOTA_DEFAULT_DAY` / `_WEEK` / `_MONTH`
- **Tests**: `AnalysisLimitsServiceTest`: defaults filled in per value, `0` allowed, negative values,
  day > week and week > month refused (also against a default), invalid defaults fail the
  constructor, an unknown user is `USER_NOT_FOUND`; the mapper test: 400 `invalid_limits`

### WP5: Limits in user management

- **Status**: open
- **Depends on**: WP4
- **Files**: `domain/identity/core/.../inbound/ManageUsersPort.java`, `.../core/model/UserAccount.java`, `.../core/service/UserManagementService.java`, `.../core/service/UserManagementServiceTest.java`, `bff/impl/.../UsersApiDelegateImpl.java`, `bff/impl/.../mapper/UserAccountToUserDtoMapperTest.java`
- **Steps**:
  - [ ] Extend `update` and `UserAccount`; the delegate passes `Optional.empty()` until WP6
- **Tests**: `UserManagementServiceTest`: limits set, reset to the default, unchanged when not given,
  refused when invalid, a stale version is `CONCURRENT_UPDATE`, and a role change succeeds for a user
  whose stored limits no longer fit the defaults

### WP6: Limits in the users API

- **Status**: open
- **Depends on**: WP5
- **Files**: `bff/api/.../model/AnalysisLimitsDto.java`, `bff/api/.../model/UpdateUserRequest.java`, `bff/api/.../model/UserDto.java`, `bff/impl/.../UsersApiDelegateImpl.java`, `bff/impl/.../mapper/AnalysisLimitsDtoToAnalysisLimitsMapper.java`, `bff/impl/.../mapper/UserAccountToUserDtoMapper.java`, `bff/impl/.../mapper/UserAccountToUserDtoMapperTest.java`, `artifact/backend/src/test/.../UsersApiIntegrationTest.java`
- **Steps**:
  - [ ] Accept and return the limits
- **Tests**: `UsersApiIntegrationTest`: a new user has `null` limits and the configured defaults as
  effective ones (read from the properties, since plan 2 raises them for the tests); a PATCH sets
  5 / 20 / 50 and resets them; day > week answers 400 `invalid_limits`, a stale version 409, a
  caller without `user:manage` 403; the user's session survives the change

### WP7: API types in the frontend

- **Status**: open
- **Depends on**: WP1, WP6
- **Files**: `artifact/frontend/openapi.json`, `artifact/frontend/src/shared/api/schema.d.ts`, `artifact/frontend/src/shared/api/types.ts`, `artifact/frontend/src/features/roles/model/permissionGroups.ts`, `artifact/frontend/src/features/users/model/guardRails.spec.ts`, `artifact/frontend/src/shared/i18n/locales/en.json`, `artifact/frontend/src/shared/i18n/locales/tr.json`
- **Steps**:
  - [ ] `mise run api-types`; type the two limits on `User`; list and label the new permission
- **Tests**: the type-check and the existing `permissionGroups.spec.ts`

### WP8: Limits on the Users page

- **Status**: open
- **Depends on**: WP7
- **Files**: `artifact/frontend/src/features/users/model/limits.ts`, `artifact/frontend/src/features/users/model/limits.spec.ts`, `artifact/frontend/src/features/users/components/LimitsDialog.vue`, `artifact/frontend/src/features/users/components/UserManager.vue`, `artifact/frontend/src/shared/i18n/locales/en.json`, `artifact/frontend/src/shared/i18n/locales/tr.json`, `e2e/tests/users.e2e.ts`
- **Steps**:
  - [ ] Column, row action and dialog; what the column shows is decided in `limits.ts`
  - [ ] Text for `errors.invalid_limits`
- **Tests**: `limits.spec.ts`: default, own, partly own and unlimited users; `users.e2e.ts`: an admin
  sets a new user's limits to 5 / 20 / 50, sees them in the row, sets them back to the default, and
  sees the error for day > week

### WP9: Defaults in the Compose setup

- **Status**: open
- **Depends on**: WP4
- **Files**: `deploy/docker-compose.yml`, `deploy/.env.example`
- **Steps**:
  - [ ] Pass the three variables of WP4 to the platform, like `PLATFORM_PASSWORD_MIN_LENGTH`
- **Tests**: none of its own; `docker compose config` resolves the defaults to 1, 3 and 10

## Tests

Each work package's tests. The issue's criteria on starting analyses are proved in plan 2.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/user-guide.md` section "3. Log in", the Users paragraph | The Limits column and dialog; that the limits are not enforced yet (plan 2 removes this sentence) |
| Text | `docs/login-and-backend.md` section "Login" | `UserDto` and `PATCH /api/users/{id}` with limits and `invalid_limits`; `analysis:unlimited` held by ADMIN only; the three variables with default and range |
| Screenshot | `docs/screenshots/users.png` and `docs/screenshots/light/users.png`, retaken | The Users page with the Limits column: the admin unlimited, `maria` with 5 / 20 / 50 (set in `e2e/screenshots/users.shot.ts`), `tom` on the default |
| Screenshot | `docs/screenshots/roles.png` and `docs/screenshots/light/roles.png`, retaken | The Roles page, where ADMIN lists the new permission |

## Out of scope

- Refusing a start, the remaining analyses on New analysis and `GET /api/me/analysis-quota`: plan 2.
- Limits when a user is created: an admin sets them afterwards in the row.
- Variables of their own in the Ansible setup (`deploy/server`).

## Open questions

- The issue asks for `CHECK >= 0` on the columns. The plan leaves it out and validates in the core
  (see Design). Adding it means a name for check constraints in the naming convention and its test
  first. Is the core's validation enough? Recommended: yes.
- After this plan's release, and until plan 2 is released, the Users page shows limits that are not
  enforced. It lets admins set limits before they apply. Is that acceptable? Recommended: yes.
