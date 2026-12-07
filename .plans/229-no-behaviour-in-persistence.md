# Plan: No behaviour in the persistence layer

- **Issue**: #229 (Decision: no behaviour in the persistence layer, with enforcement and agent instructions)
- **Plan**: 1 of 1 for this issue; depends on: none
- **Version bump**: minor (docs/coding-convention/repository-versioning-and-releases.md)

## Goal

A persistence adapter stores and loads what the domain decided, and nothing else. The decision is
written down in the persistence convention, the code that breaks it today is moved into the domain
cores (`AnalysisEntity.applyState` / `replaceImported`, `replaceImported` on the port, the two
`assignOwnerWhereMissing` writes, the field copying of `JpaUserRepositoryAdapter#save`), two new
ArchUnit rules fail the build on an entity with logic or an adapter that sets entity fields, and the
review agent (and, manually, the plan skill) flags what the rules cannot see.

## Affected parts and their conventions

- Backend domain cores and adapters (`analysis`, `settings`, `identity`):
  [backend-java-persistence.md](../docs/coding-convention/backend-java-persistence.md),
  [backend-java-package-structure.md](../docs/coding-convention/backend-java-package-structure.md).
- Backend ArchUnit (`artifact/backend/src/test/.../PersistenceArchitectureTest.java`):
  [coding-convention/README.md](../docs/coding-convention/README.md) ("Changing a convention").
- Agent prompts (`scripts/agent/prompts/`): [agentic-development.md](../docs/agentic-development.md).

## Design

**The decision.** Behaviour is any choice the persistence code makes on its own: which fields a
write covers, in which case a row is written, which value a field gets (a default, an owner, a
copy of the stored value), a guard on the row's state (`findByIdAndSource(EXTERNAL)` before a
replace). All of it is the core's: the core builds the complete record it wants stored and the
adapter writes it whole. What stays in the adapter, as storage and not behaviour: mapping, the query
criteria a port method's parameters give, the optimistic-lock check, the audit fields
(`@CreatedDate`, `@LastModifiedDate`, which the convention already gives to persistence), and
exception translation (`DuplicateKeyException`).

**An update writes the whole record.** `JpaAnalysisRepositoryAdapter#update` and
`JpaUserRepositoryAdapter#save` keep loading the managed entity and checking the version (JPA
forbids changing a managed entity's version), then copy the record onto it with a MapStruct update
method: an overload `void map(<Record> source, @MappingTarget <X>Entity target)` in the existing
`<Record>To<X>EntityMapper`, which ignores only the ID, the version and the audit fields. The
mapper rules (`mappers_are_named_after_their_mapping`, `mapper_methods_are_named_map`) already allow
it; it maps the same two types. MapStruct's update method clears and refills the managed
`roleIds` set instead of replacing it, which Hibernate needs (proved by the existing
`updatingAUserReplacesItsFieldsAndRoleAssignments`). `AnalysisEntity.applyState` and
`replaceImported` are deleted.

This is safe because the cores already build complete records: every `AnalysisTransitionService`
transition copies spec, owner, creation time and visibility; `AnalysisVisibilityService` starts from
the stored record; `ExternalAnalysisService#register` keeps the stored owner (`refreshedOwner`) and
visibility (`withVisibilityOf`) itself. So the analysis port's `replaceImported` becomes the same
write as `update` and is removed; the core already guarantees it replaces an imported row (it found
it by `externalRef`).

**Assigning missing owners moves to the cores.** `assignOwnerWhereMissing(owner)` on
`AnalysisRepositoryPort` and `PresetRepositoryPort` is replaced by `List<…> findWithoutOwner()`
(read-only, the existing `findByOwnerIsNull`). `AnalysisService#assignUnowned` builds each record
with the owner (a new `AnalysisTransitionService#ownedBy`) and writes it with its existing private
`update`; `PresetService#assignUnowned` builds the `Preset` with the canonical constructor and
`save`s it, as the test fake in `PresetServiceTest` already does. Both return the count, so the
inbound ports and the orchestration use cases do not change. Each record is now its own
transaction instead of one for all: the assignment runs once, when the first admin exists, and a
failure part-way leaves the rest unowned for the next start, which assigns them.

**`updatedAt` in `JpaUserRepositoryAdapter#save`.** It keeps clearing `updatedAt` on the managed
entity so that every save writes the row and auditing moves the time: an audit field, so persistence
owns it, and the adapter rule below allows exactly that setter.

**Enforcement** (two rules in `PersistenceArchitectureTest`, next to `entities_have_a_version`):

- `entities_hold_only_state`: a class in `adapter.*.entity` declares no method other than an
  accessor (`get` / `is` / `set` + the name of one of its fields, which touches only that field and
  calls no method), an override of a supertype's method (`equals`, `hashCode`, `isNew`, `getId`,
  `convertToDatabaseColumn`, …) or a JPA lifecycle callback (`@PostLoad`, `@PostPersist`, …); its
  constructors only set fields. `applyState` fails it.
- `persistence_adapters_write_entities_only_through_mappers`: a class in the root of
  `adapter.persistence` calls no `set…` method of a class in `adapter.*.entity`, except the setter
  of a field carrying one of `AUDITING_ANNOTATIONS`. `entity.setOwner(owner)` and `copyOnto` fail it.

Each rule is proved to fail by a test that checks it against fixture classes of a made-up domain
(`…domain.sample.adapter.persistence` and `….entity` in the backend's test source set, which
`PersistenceArchitectureTest` does not import: `DoNotIncludeTests`), the way the library proves its
checks with `SamplePersistenceConventionsTest`.

What ArchUnit cannot see (a filter in a query that is a domain rule, a mapper that ignores a domain
field) goes to the review agent's checks and the developer agent's rules, and to the plan skill by
hand.

## Work packages

Packages without a dependency between them can be implemented in parallel. A package that changes
a port also changes its adapter and fakes, so the build stays green after each one.

### WP1: Analysis updates write the whole record

- **Status**: open
- **Depends on**: none
- **Files**: `artifact/backend/domain/analysis/adapter/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/adapter/persistence/mapper/AnalysisToAnalysisEntityMapper.java`, `artifact/backend/domain/analysis/adapter/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/adapter/persistence/entity/AnalysisEntity.java`, `artifact/backend/domain/analysis/adapter/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/adapter/persistence/JpaAnalysisRepositoryAdapter.java`, `artifact/backend/domain/analysis/adapter/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/adapter/persistence/JpaAnalysisRepositoryAdapterTest.java`
- **Steps**:
  - [ ] Add the `@MappingTarget` overload; `update` and `replaceImported` use it; delete `applyState` and `replaceImported` from the entity.
- **Tests**: in `JpaAnalysisRepositoryAdapterTest`, `updateKeepsTheSpecAndCreationTime`,
  `anUpdateAndAReplaceImportedKeepTheStoredOwner` and `aRunUpdateAndAReplaceImportedKeepTheStoredVisibility`
  tested the adapter's choices: replace them with one test that an update stores every field of the
  record (spec, owner, visibility and its time, creation time, run state, external ref) and raises the
  version by one. The stale-write and missing-row tests stay as they are.

### WP2: Remove replaceImported from the analysis port

- **Status**: open
- **Depends on**: WP1
- **Files**: `artifact/backend/domain/analysis/core/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/core/outbound/persistence/AnalysisRepositoryPort.java`, `artifact/backend/domain/analysis/core/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/core/service/ExternalAnalysisService.java`, `artifact/backend/domain/analysis/core/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/core/service/Fakes.java`, `artifact/backend/domain/analysis/core/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/core/service/ExternalAnalysisServiceTest.java`, `artifact/backend/domain/analysis/adapter/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/adapter/persistence/JpaAnalysisRepositoryAdapter.java`, `artifact/backend/domain/analysis/adapter/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/adapter/persistence/JpaAnalysisRepositoryAdapterTest.java`, `artifact/backend/domain/analysis/adapter/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/adapter/persistence/V2AnalysisVersionMigrationTest.java`
- **Steps**:
  - [ ] `ExternalAnalysisService#register` writes a refreshed import with `update`; correct the port's comment on `update` (it writes the whole record).
  - [ ] Remove `replaceImported` from the port, the adapter (with `findByIdAndSource` if nothing else uses it) and the fake.
- **Tests**: the adapter tests that called `replaceImported` call `update`
  (`aStaleReplaceImportedFailsAndLeavesTheNewerRowUnchanged`, `findsAndReplacesImportedRecordsByTheirSource`,
  `V2AnalysisVersionMigrationTest`); `platformRunsAreNeverReplacedAsImported` is deleted (the guard is
  gone). `ExternalAnalysisServiceTest` keeps proving that a refresh keeps the stored owner and the
  visibility (`aNewImportGetsTheGivenOwnerAndARefreshKeepsTheStoredOne`,
  `changedFilesUpdateAPublicImportAndKeepItPublic`) and that a stale write is `CONCURRENT_UPDATE`.

### WP3: The analysis core assigns missing owners

- **Status**: open
- **Depends on**: WP2
- **Files**: `artifact/backend/domain/analysis/core/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/core/outbound/persistence/AnalysisRepositoryPort.java`, `artifact/backend/domain/analysis/core/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/core/service/AnalysisService.java`, `artifact/backend/domain/analysis/core/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/core/service/AnalysisTransitionService.java`, `artifact/backend/domain/analysis/core/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/core/service/Fakes.java`, `artifact/backend/domain/analysis/core/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/core/service/AnalysisServiceTest.java`, `artifact/backend/domain/analysis/adapter/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/adapter/persistence/JpaAnalysisRepositoryAdapter.java`, `artifact/backend/domain/analysis/adapter/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/adapter/persistence/JpaAnalysisOwnerTest.java`, `artifact/backend/domain/analysis/adapter/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/analysis/adapter/persistence/V3AnalysisOwnerMigrationTest.java`
- **Steps**:
  - [ ] Replace `assignOwnerWhereMissing` by `findWithoutOwner` in the port, the adapter and the fake; `assignUnowned` assigns in the core.
- **Tests**: `AnalysisServiceTest`: `assignUnowned` gives only the unowned records the owner, raises
  their version, returns their count, and returns 0 when run again. `JpaAnalysisOwnerTest` and
  `V3AnalysisOwnerMigrationTest` test `findWithoutOwner` (only the rows without an owner, the migrated
  ones included) instead of the assignment.

### WP4: The settings core assigns missing preset owners

- **Status**: open
- **Depends on**: none
- **Files**: `artifact/backend/domain/settings/core/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/settings/core/outbound/persistence/PresetRepositoryPort.java`, `artifact/backend/domain/settings/core/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/settings/core/service/PresetService.java`, `artifact/backend/domain/settings/core/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/settings/core/service/PresetServiceTest.java`, `artifact/backend/domain/settings/adapter/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/settings/adapter/persistence/JpaPresetRepositoryAdapter.java`, `artifact/backend/domain/settings/adapter/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/settings/adapter/persistence/JpaPresetRepositoryAdapterTest.java`
- **Steps**:
  - [ ] Replace `assignOwnerWhereMissing` by `findWithoutOwner` in the port, the adapter and the test fake; `PresetService#assignUnowned` assigns.
- **Tests**: `PresetServiceTest`: only unowned presets get the owner, the count is returned, a second
  run returns 0. `JpaPresetRepositoryAdapterTest`: `assignOwnerWhereMissingSetsOnlyMissingOwnersAndRaisesTheirVersion`
  becomes a test that `findWithoutOwner` returns only presets without an owner.

### WP5: User saves copy through the mapper

- **Status**: open
- **Depends on**: none
- **Files**: `artifact/backend/domain/identity/adapter/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/identity/adapter/persistence/mapper/UserToUserEntityMapper.java`, `artifact/backend/domain/identity/adapter/src/main/java/tr/girgin/backend/trading/analysis/platform/domain/identity/adapter/persistence/JpaUserRepositoryAdapter.java`
- **Steps**:
  - [ ] Add the `@MappingTarget` overload (ignoring ID, version, `createdAt`, `updatedAt`); `copyOnto` keeps the version check and the `updatedAt` reset and maps the rest.
- **Tests**: the existing `JpaIdentityRepositoryTest` proves it unchanged: field and role replacement
  (`updatingAUserReplacesItsFieldsAndRoleAssignments`, `aResaveThatOnlyChangesTheRoleAssignmentsMovesUpdatedAt`),
  `createdAt` kept and `updatedAt` moved, the stale writes, the duplicate username.

### WP6: ArchUnit rules for entities and adapters

- **Status**: open
- **Depends on**: WP1, WP3, WP4, WP5
- **Files**: `artifact/backend/src/test/java/tr/girgin/backend/trading/analysis/platform/PersistenceArchitectureTest.java`, `artifact/backend/src/test/java/tr/girgin/backend/trading/analysis/platform/PersistenceBehaviourRulesTest.java`, `artifact/backend/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/sample/adapter/persistence/entity/SampleEntity.java`, `artifact/backend/src/test/java/tr/girgin/backend/trading/analysis/platform/domain/sample/adapter/persistence/JpaSampleRepositoryAdapter.java`
- **Steps**:
  - [ ] Add `entities_hold_only_state` and `persistence_adapters_write_entities_only_through_mappers`.
  - [ ] `PersistenceBehaviourRulesTest` imports the two fixtures (a `SampleEntity` with a copy method and a setter that calls a method, an adapter that calls a domain-field setter and an audit-field setter) and asserts each rule reports exactly the violations it should, and none for the accessors, overrides, callback and audit setter.
- **Tests**: `PersistenceArchitectureTest` passes on the code of WP1–WP5; `PersistenceBehaviourRulesTest` proves both rules fail on a violation.

### WP7: Agent prompts check the rule

- **Status**: open
- **Depends on**: none
- **Files**: `scripts/agent/prompts/review.md`, `scripts/agent/prompts/implement.md`
- **Steps**:
  - [ ] `review.md`: a **Persistence** item next to **REST endpoints**, linking the new section of `backend-java-persistence.md`: an adapter, entity or mapper that chooses which fields a write covers, guards a write by the row's state, or sets a value the record did not carry is `MAJOR`; a port write that does not take the whole record from the core is `MAJOR`.
  - [ ] `implement.md`: one rule bullet next to the REST one: the core builds the complete record, the adapter writes it whole.
- **Tests**: none beyond the existing doc-link check (`scripts/agent/test_doc_links.py`).

## Tests

Each work package's tests. `mise run build` green after WP6 proves that the current code follows the
rule.

## Docs to update

| What | Where | Change |
|---|---|---|
| Text | `docs/coding-convention/backend-java-persistence.md` | A section "No behaviour in the persistence layer" (the decision, its reason from #207's review, what is storage and what is behaviour as in "Design"); a bullet under "Rules" linking it; the entity paragraph after the reasons list loses "beyond copying state between two entities of the same table"; "Partial updates" becomes "Updates of a managed entity" (load, version check, the mapper's `@MappingTarget` overload, `saveAndFlush`); "Optimistic locking" drops `#replaceImported` and "copies the fields"; the "Users" bullet of "Timestamps" says the mapper copies; two rows in "Where it is checked" |
| Text | `docs/coding-convention/backend-java-package-structure.md` | "mappers are `SourceToTargetMapper` with one `map` method": plus the `@MappingTarget` overload of a persistence mapper |
| Text | `docs/coding-convention/README.md` | The persistence row of the table names "no behaviour in adapters and entities" |
| Text, **manual** | `.claude/skills/plan-from-issue/SKILL.md`, section 3 | The agents cannot edit `.claude/`, so the developer adds this in the same pull request (or the session commits it): a bullet **Persistence** next to **REST endpoints**: "a plan never gives a persistence adapter, entity or mapper a choice: the core builds the complete record and the port writes it whole; a write of some fields is a core transition, not an adapter method ([no behaviour in the persistence layer](../../../docs/coding-convention/backend-java-persistence.md#no-behaviour-in-the-persistence-layer))" |
| Screenshot | none | No page changes |

## Out of scope

- `JpaAnalysisDefaultsRepositoryAdapter`, `JpaPresetRepositoryAdapter#save` and
  `JpaRoleRepositoryAdapter` merge the record as it is and need no change.
- A build rule on which targets an update mapper ignores (only ID, version and audit fields): the
  review agent checks it; a follow-up issue if reviews keep finding it.

## Open questions

- **Move `assignOwnerWhereMissing` into the cores (WP3, WP4), or keep it as a bulk write that the
  adapter rule exempts?** Its condition and value are named by the port, so it can be read as
  storage. Recommended: move it; it is the one adapter code that sets a domain field, the cores'
  test fakes already implement it this way, and an exemption would weaken the rule for every later
  adapter. The cost is one transaction per record instead of one for all (see "Design").
- **Prove the ArchUnit rules with fixture classes (WP6)?** No `PersistenceArchitectureTest` rule has
  such a test today; the library's catalog checks do. Recommended: yes for these two, since their
  conditions are custom code (accessor detection, the audit-field exemption) that could pass
  everything by mistake.
