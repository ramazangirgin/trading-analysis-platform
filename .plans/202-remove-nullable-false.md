# Plan: Remove nullable = false from the JPA mappings and forbid it with Checkstyle

- **Issue**: #202 (Remove nullable = false from the JPA mappings and forbid it with Checkstyle)
- **Plan**: 1 of 1 for this issue; depends on: none
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

No entity or embeddable repeats a migration's `NOT NULL` with `nullable = false`, and a new project
rule `TAP-P1` fails the build on a JPA column mapping in main code that sets `nullable`.

## Affected parts and their conventions

- Backend persistence adapters: [backend-java-persistence.md](../docs/coding-convention/backend-java-persistence.md),
  [backend-database-naming.md](../docs/coding-convention/backend-database-naming.md).
- Checkstyle config and custom checks module: [backend-java-checkstyle.md](../docs/coding-convention/backend-java-checkstyle.md#adding-or-changing-a-rule),
  [build-logic/checkstyle-rules/README.md](../build-logic/checkstyle-rules/README.md).

## Design

- **Counts today**: 43 uses in the 10 files the issue names (the issue says 42), all on `@Column`,
  all in `src/main`; none in test code, none with `nullable = true`.
- **Behaviour does not change.** `ddl-auto=validate` ignores nullability, and the database keeps every
  `NOT NULL`. Hibernate's own null check (`hibernate.check_nullability`) is off in the application
  (Bean Validation is on its classpath); in an adapter test without it, a `null` now fails at the
  database instead of in Hibernate, and no test asserts on that (`PropertyValueException` is not used).
- **The rule is an instance of the existing `ForbiddenAnnotationCheck`, no new Java and no regexp.**
  It already forbids an attribute on configured annotations (`TAP-M3`) and resolves imports, so
  `TAP-P1` is `annotations = jakarta.persistence.Column, jakarta.persistence.JoinColumn,
  jakarta.persistence.MapKeyColumn, jakarta.persistence.MapKeyJoinColumn, jakarta.persistence.OrderColumn`
  (every `jakarta.persistence` column annotation with a `nullable` attribute), `attributes = nullable`,
  with a suggestion pointing to the migration's `NOT NULL`. It reports the attribute whatever its
  value: `nullable = true` is the default, so it repeats nothing either. A `RegexpSinglelineJava`
  (as `TAP-D5`) was rejected: it would miss a mapping split over lines by the formatter and match
  text outside annotations.
- **Id `TAP-P1`**, a new group `P` (persistence): the existing groups are Spring, MapStruct, logging,
  etc.; JPA fits none (see "Open questions").
- **Main code only**, like `TAP-M3`: a `SuppressionSingleFilter` for `TAP-P1` with the same `files`
  pattern, and a `sources` file `main` next to the fixtures.
- The rule goes in at `error` after WP1 and WP2, which remove its findings. Its documentation rows
  (catalogue, check reference, index) are part of WP3, because `DocumentationTest` fails without the
  catalogue row.

## Work packages

Packages without a dependency between them can be implemented in parallel.

### WP1: Analysis and settings mappings

- **Status**: open
- **Depends on**: none
- **Files**: `artifact/backend/domain/analysis/adapter/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/adapter/persistence/entity/AnalysisEntity.java`,
  `.../analysis/adapter/persistence/entity/AnalysisIdEmbeddable.java`,
  `.../analysis/adapter/persistence/entity/AnalysisSpecEmbeddable.java`,
  `.../analysis/adapter/persistence/entity/RunStatsEmbeddable.java`,
  `artifact/backend/domain/settings/adapter/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/settings/adapter/persistence/entity/PresetEntity.java`,
  `.../settings/adapter/persistence/entity/PresetIdEmbeddable.java`
- **Steps**:
  - [ ] Remove every `nullable = false` from `@Column`; leave the other attributes as they are.
- **Tests**: the existing tests of `:backend:domain:analysis:adapter` and `:backend:domain:settings:adapter`
  (repository tests, `*PersistenceConventionsTest`, `ddl-auto=validate`) pass unchanged.

### WP2: Identity mappings

- **Status**: open
- **Depends on**: none
- **Files**: `artifact/backend/domain/identity/adapter/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/identity/adapter/persistence/entity/RoleEntity.java`,
  `.../identity/adapter/persistence/entity/RoleIdEmbeddable.java`,
  `.../identity/adapter/persistence/entity/UserEntity.java`,
  `.../identity/adapter/persistence/entity/UserIdEmbeddable.java`
- **Steps**:
  - [ ] Remove every `nullable = false` from `@Column`.
- **Tests**: the existing tests of `:backend:domain:identity:adapter` pass unchanged.

### WP3: Project rule TAP-P1

- **Status**: open
- **Depends on**: WP1, WP2
- **Files**: `config/checkstyle/checkstyle.xml`,
  `build-logic/checkstyle-rules/src/test/resources/rules/TAP-P1/Violation.java`,
  `build-logic/checkstyle-rules/src/test/resources/rules/TAP-P1/Compliant.java`,
  `build-logic/checkstyle-rules/src/test/resources/rules/TAP-P1/sources`,
  `build-logic/checkstyle-rules/docs/ForbiddenAnnotationCheck.md`,
  `build-logic/checkstyle-rules/README.md`,
  `docs/coding-convention/backend-java-checkstyle.md`
- **Steps**:
  - [ ] Add the module after `TAP-M3` and its `SuppressionSingleFilter` after `TAP-M3`'s.
  - [ ] `Violation.java`: `nullable = false` and `nullable = true` on `@Column`, on a qualified
    `@jakarta.persistence.Column`, on `@JoinColumn`, and on a `@Column` split over lines, each marked.
  - [ ] `Compliant.java`: `@Column` without `nullable`, and a `@Column(nullable = false)` of a
    non-JPA annotation type imported from another package (not reported).
- **Tests**: `ProjectRulesTest` proves `TAP-P1` on the fixtures in `src/main` (the rule fails on a
  mapping that uses it); `DocumentationTest` finds the catalogue row; `mise run build` passes with the
  rule active on every backend module.

## Tests

Each work package's tests; `grep -rn "nullable *= *false" artifact` finds nothing in the end.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/coding-convention/backend-java-checkstyle.md`, "Project rules" | add `P` (persistence) to the id groups; a `TAP-P1` row in the rules catalogue (main, `ForbiddenAnnotationCheck`, parameters, reason: Flyway owns nullability and `validate` does not compare it, bad / good); `TAP-P1` in the list of settings that limit where a check applies ("Six" becomes "Seven") |
| Text | `build-logic/checkstyle-rules/docs/ForbiddenAnnotationCheck.md`, "Project rules that use it"; `build-logic/checkstyle-rules/README.md`, "The checks" | a `TAP-P1` row; `TAP-P1` in the check's rule list |
| Text | `docs/coding-convention/backend-java-persistence.md`, "Flyway owns the schema", the row version row of the type table, "Optimistic locking" | nullability lives in the migration only and a mapping does not repeat it (`TAP-P1`); `@Version @Column(name = "VERSION") Long version` in both places |
| Text | `docs/coding-convention/backend-database-naming.md`, the entity example | drop `nullable = false` from both `@Column`s |
| Screenshot | none | no page changes |

## Out of scope

- `optional = false` on `@Basic`, `@ManyToOne`, `@OneToOne`: not used today, and it also changes
  fetching and join behaviour, so it is not a pure repetition.
- Other attributes that repeat the migration (`length`, `unique`, `columnDefinition`): a separate issue
  if wanted; `columnDefinition` is needed for the PostgreSQL enum types.

## Open questions

- Id: a new group `TAP-P1` (persistence), or `TAP-D10` in the Spring group? The plan uses `TAP-P1`.
- The rule forbids `nullable` with any value, not only `nullable = false` (the issue's wording),
  since `true` is the default. Agreed?
