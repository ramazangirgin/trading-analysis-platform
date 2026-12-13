# Backend: Java persistence

How the backend stores data: Spring Data JPA with Hibernate on PostgreSQL, the schema owned by
Flyway. Where each persistence class lives, how domain types map to columns, and which check
enforces each rule. Table, column and type names follow
[backend-database-naming.md](backend-database-naming.md). Packages follow
[backend-java-package-structure.md](backend-java-package-structure.md).

## Rules

- **Only Spring Data JPA / Hibernate.** Production code uses no `JdbcClient`, `JdbcTemplate`,
  `NamedParameterJdbcTemplate`, raw `DataSource` or `Connection` (`java.sql`, `javax.sql`). The one
  exception is `javax.sql.DataSource` in a `<Domain>PersistenceConfiguration`, which only hands it to
  the domain's Flyway bean. Test code
  uses no `org.springframework.jdbc`; the test fixtures may create the database and a `DataSource`
  to run the migrations. Neither uses a native query (`@Query(nativeQuery = true)`, `@NativeQuery`,
  `EntityManager.createNativeQuery`, Hibernate's `createNativeMutationQuery`, stored procedure
  queries). Queries are derived methods, JPQL `@Query`, or `Specification`s. The reasons:
  - one mapping per table instead of SQL strings that drift from the migrations;
  - every query is typed against the entities, so a rename fails at startup instead of at run time;
  - Hibernate checks every entity against the schema at startup (`ddl-auto=validate`).
- **No `spring-jdbc` declared.** `spring-jdbc` is not in the version catalog and no module declares
  it. It still arrives at runtime: Spring Data JPA needs `spring-orm`, whose `JpaTransactionManager`
  and exception translation are built on it. So the compiler cannot stop an import; ArchUnit
  (main code) and Checkstyle (test code) do.
- **Flyway owns the schema.** `spring.jpa.hibernate.ddl-auto=validate`: Hibernate never creates or
  alters a table, and an entity that does not match its migration fails at startup. Every schema
  change is a new migration ([backend-database-naming.md](backend-database-naming.md#migrations)).
  Nullability lives in the migration (`NOT NULL`) only: a mapping does not repeat it with
  `nullable` (`TAP-P1`).
- **The domain core knows nothing of persistence.** A core never imports `jakarta.persistence`,
  `org.hibernate` or `org.springframework.data`. Entities, embeddables, converters and repositories
  live in the adapter, and MapStruct maps entity ↔ domain model at the adapter boundary. The
  `*RepositoryPort` interfaces stay persistence-agnostic.
- **No behaviour in the persistence layer.** Adapters, entities and persistence mappers store and
  load what the core decided ([details](#no-behaviour-in-the-persistence-layer)).

## No behaviour in the persistence layer

A persistence adapter stores and loads what the domain decided, and nothing else. The reason: a rule
that lives in an adapter is invisible to the core's tests and to the next reader of the core (the
review of #207 found an owner kept and a visibility guarded inside `replaceImported`, rules that the
core's fakes did not have).

**Behaviour** is any choice the persistence code makes on its own: which fields a write covers, in
which case a row is written, which value a field gets (a default, an owner, a copy of the stored
value), a guard on the row's state (a `findByIdAndSource` before a replace). All of it is the core's:
the core builds the complete record it wants stored, and the adapter writes it whole. A write of some
fields is a core transition that builds a new record, never an adapter method; a bulk write of "all
rows where …" with a value is a read of those rows (`findWithoutOwner`) and a write of each.

**Storage**, which stays in the adapter: mapping, the query criteria that a port method's parameters
give, the optimistic-lock check, the audit fields (`@CreatedDate`, `@LastModifiedDate`) and exception
translation (`DuplicateKeyException`).

ArchUnit checks what it can see: an entity holds only state, and an adapter sets no entity field
except an audit one ([Where it is checked](#where-it-is-checked)). The review checks the rest: a
query filter that is a domain rule, a mapper that ignores a domain field.

## One schema per domain

Each domain keeps its tables, enum types, constraints and indexes in a PostgreSQL schema of its own
(`"ANALYSIS"`, `"SETTINGS"`, `"IDENTITY"`), the database side of the package boundary
([package structure](backend-java-package-structure.md)). Nothing of the application is in `public`.

- **No object crosses a schema**: no foreign key, view, type or function refers to another domain's
  schema. A domain refers to another one's data by plain ID, and logic that needs both lives in
  `orchestration`.
- **`<Domain>PersistenceConfiguration`** (`AnalysisPersistenceConfiguration`, …) sits in the root of
  the domain's `adapter.persistence` package and is the one place that names the schema:
  - `public static final String SCHEMA = "ANALYSIS";`, used by the entities and the Flyway bean;
  - the domain's own `@Bean(initMethod = "migrate") Flyway analysisFlyway(DataSource)`: the schema
    is Flyway's default schema (so the history table is `"ANALYSIS"."FLYWAY_SCHEMA_HISTORY"`),
    Flyway creates it (`createSchemas(true)`, no `CREATE SCHEMA` in a migration), and the location
    is derived from the configuration class's own package, never written by hand.
- **Why Boot's Flyway auto-configuration backs off, and Hibernate still waits.** Boot creates its
  `Flyway` bean only when there is none; there are three, so it backs off, and each bean migrates
  its domain when created (`initMethod`). `flyway-core` stays on the classpath: Boot treats every
  `Flyway` bean as a database initializer and makes the `EntityManagerFactory` depend on all of
  them, so Hibernate validates only after every domain is migrated.
- **Migrations live under the configuration's package** (`…/adapter/persistence/migration/`), not in
  `db/migration`: every adapter jar is on one classpath, so `classpath:db/migration` would return
  every domain's files to every domain's Flyway. Versions are per domain, from `V1`.
- **Why `schema =` stays on every entity**, written as the domain's constant
  (`@Table(name = "ANALYSES", schema = AnalysisPersistenceConfiguration.SCHEMA)`; likewise
  `@CollectionTable`). JPA and Hibernate have no per-package default schema. Rejected:
  `hibernate.default_schema` is one value per persistence unit (a persistence unit, entity manager
  factory and transaction manager per domain); an `orm.xml` per domain lists every entity;
  a naming strategy does not see the entity's package. The entity rule below fails an entity
  without it.
- **Qualified types in mappings**: `columnDefinition = "\"ANALYSIS\".\"ANALYST\"[]"` and the
  `@ColumnTransformer` cast are written qualified. At run time the search path is `"$user", public`,
  where an unqualified type does not exist, so the first insert would fail.

Giving a domain persistence:

1. `<Domain>PersistenceConfiguration` with `SCHEMA` and the Flyway bean; `flyway-core` as
   `implementation` of the adapter module.
2. The migration folder `…/adapter/persistence/migration/` with `V1__<change>.sql`, every name
   qualified.
3. A `<Domain>PersistenceConventionsTest` extending `DomainPersistenceConventionsTest`
   ([Tests](#tests)). Without it `domainPersistenceTestsCheck` fails.

## Where each class lives

```
domain/<d>/adapter/persistence/
  <Domain>PersistenceConfiguration   the domain's schema constant and Flyway bean
  Jpa<X>RepositoryAdapter     implements the port (@Component, package-private)
  <X>JpaRepository            Spring Data repository (package-private, used by its adapter only)
  entity/                     @Entity, @Embeddable, AttributeConverter: public, the root uses them
  mapper/                     MapStruct mappers entity <-> domain
```

| Kind | Suffix | Example | Place |
|---|---|---|---|
| `@Entity` | `Entity` | `AnalysisEntity`, `UserEntity` | `adapter.<port>.entity` |
| `@Embeddable` | `Embeddable` | `AnalysisSpecEmbeddable`, `UserIdEmbeddable` | `adapter.<port>.entity` |
| `AttributeConverter` | `AttributeConverter` | `UsernameAttributeConverter` | `adapter.<port>.entity` |
| Spring Data repository | `JpaRepository` | `AnalysisJpaRepository` | `adapter.persistence`, next to its adapter |
| Port implementation | `Jpa<X>RepositoryAdapter` | `JpaAnalysisRepositoryAdapter` | `adapter.persistence` |

The suffix says what a class is, so `Analysis` (domain) and `AnalysisEntity` (table) are never
confused, in code or in a stack trace. The suffix is on the class only: the table keeps the name its
migration gives it (`@Table(name = "ANALYSES", schema = AnalysisPersistenceConfiguration.SCHEMA)`),
and JPQL uses the class name
(`select a from AnalysisEntity a`).

## Mapping domain types

Every value the code stores has one Java type in the domain core, one on the entity and one column
type. A column type or an entity field type outside this table fails the build
([Where it is checked](#where-it-is-checked)).

| Kind of value | Domain core | Entity field (Hibernate mapping) | Column | Ruled out | In the code today |
|---|---|---|---|---|---|
| Text | `String` (or a single-value wrapper) | `String`, default mapping; a wrapper through `@Convert` | `TEXT` | `VARCHAR(n)`, `CHAR(n)` | every text column |
| An ID (`PresetId`, `AnalysisId`, `UserId`, `RoleId`) | an ID wrapper of a `String` | `@EmbeddedId` with an adapter-side `@Embeddable` holding one `String value` on column `ID` | `TEXT` | `UUID` column or `java.util.UUID` field; `SERIAL` / identity columns | every `ID` (`@EmbeddedId PresetIdEmbeddable id`) |
| Any other single-value wrapper (`Username`, `PasswordHash`, a `RoleId` in a collection) | the wrapper | The core type on the entity, with an `AttributeConverter` applied by `@Convert` (never `autoApply`) | the wrapped type's column | | `@Convert(converter = UsernameAttributeConverter.class) Username username` |
| A group of columns that is one domain value | a record | `@Embeddable` | its fields' columns | | `AnalysisSpecEmbeddable`, `RunStatsEmbeddable` |
| A flag | `boolean` | `boolean` (`Boolean` on a nullable column) | `BOOLEAN` | `CHAR(1)` / integer flags | `ENABLED`, `BUILT_IN`, `CHECKPOINT_ENABLED`, ... |
| A whole number | `int` / `long` | `int` / `long` (`Integer` / `Long` on a nullable column) | `INTEGER` / `BIGINT` | `short` / `SMALLINT` | `MAX_DEBATE_ROUNDS`, `FAILED_LOGIN_COUNT` (`INTEGER`); `TOKENS_IN`, `VERSION` (`BIGINT`) |
| A decimal amount (money, a price, a ratio stored for later) | `BigDecimal` | `BigDecimal`, default mapping | `NUMERIC` (no precision unless the domain fixes a scale: then `NUMERIC(p,s)` and the core rounds to that scale) | `float` / `double` fields, `REAL`, `DOUBLE PRECISION`, `MONEY` | `COST_USD` |
| An enum | the enum | The enum, `@Enumerated(EnumType.STRING)`, `@JdbcTypeCode(SqlTypes.NAMED_ENUM)`, `columnDefinition = "\"ANALYSIS\".\"ANALYSIS_STATUS\""` | a PostgreSQL enum type of the domain's schema whose labels are the Java constant names | text or integer columns for an enum | `STATUS`, `RATING`, `VISIBILITY`, ... (`AnalysisStatus status`) |
| A set of values that needs no foreign key | `List` / `Set` of an allowed type | The same, `@JdbcTypeCode(SqlTypes.ARRAY)`, `columnDefinition = "\"ANALYSIS\".\"ANALYST\"[]"`. An enum array also needs `@ColumnTransformer(write = "cast(? as \"ANALYSIS\".\"ANALYST\"[])")` (see below) | a one-dimensional array of an allowed column type | arrays of a ruled-out type | `List<Analyst> analysts`, `Set<Permission> permissions` |
| References to another aggregate | `Set` of the ID wrapper | An `@ElementCollection` on a join table, so the foreign key stays | a join table of `TEXT` columns | `@ManyToMany` between aggregates | `Set<RoleId> roleIds` on `USER_ROLES` |
| JSON the backend reads into or queries | a record (or `String`) | `@JdbcTypeCode(SqlTypes.JSON)` | `JSONB` | `JSON` | not used |
| A document the backend stores and returns unread | `String` | `String` | `TEXT` | | `PRESETS.PAYLOAD` (the frontend's JSON "stored as is"): `JSONB` would reorder keys and drop whitespace |
| Bytes | `byte[]` | `byte[]`, default mapping | `BYTEA` | `@Lob`, `OID`, `Byte[]` | not used |
| A moment: something happened or ends at a point on the time line | `Instant` | `Instant`, default mapping | `TIMESTAMPTZ` | `LocalDateTime` / `TIMESTAMP`, `OffsetDateTime`, `ZonedDateTime`, `java.util.Date`, `Calendar`, `java.sql.*` | `CREATED_AT`, `STARTED_AT`, `ENDED_AT`, `VISIBILITY_CHANGED_AT`, `UPDATED_AT`, `LAST_LOGIN_AT`, `LOCKED_UNTIL` ([Timestamps](#timestamps-domain-facts-and-audit-fields)) |
| A calendar date (a market's trading day) | `LocalDate` | `LocalDate`, default mapping | `DATE` | | `ANALYSES.TRADE_DATE` |
| A time of day | `LocalTime` | `LocalTime`, default mapping | `TIME` (without time zone); a zone it belongs to is a separate `TEXT` column holding a zone ID | `OffsetTime` / `TIMETZ` | not used |
| A duration | `Duration` | `Duration` with `@JdbcTypeCode(SqlTypes.INTERVAL_SECOND)` | `INTERVAL` | a number with the unit in the name (`BIGINT` `_MS`); `Duration` without the annotation (it becomes `NUMERIC` nanoseconds) | `ANALYSES.ELAPSED` |
| The row version | `Long version` on the domain record, mapped by name in both directions ([Optimistic locking](#optimistic-locking)) | `@Version @Column(name = "VERSION") Long version` | `BIGINT` | | `Long version` |

Nullability, as guidance (not checked): a primitive field maps a `NOT NULL` column, a wrapper
(`Integer`, `Long`, `Boolean`) a nullable one, since Hibernate cannot put a `NULL` into a primitive.

Why these choices:

- **No `VARCHAR(n)` or `CHAR(n)`.** PostgreSQL stores `TEXT` and `VARCHAR` the same way, so the
  length only adds a limit, and a limit is a domain rule: the core checks it and answers with a
  domain error (`PresetService` `MAX_PAYLOAD`) instead of a database error on insert. `CHAR(n)` pads
  with spaces.
- **No `UUID` column.** IDs are not all UUIDs (`AnalysisId` is `r_` plus hex or an imported run's
  name, built-in role IDs are `ADMIN`, `ANALYST`, ...), and one ID column type keeps every ID wrapper
  and every join the same. **No identity or `SERIAL` column**: the core makes the ID (`newId()`)
  before the row exists.
- **No `SMALLINT`.** It saves two bytes and adds a third integer type whose Java arithmetic widens
  anyway.
- **No `float`, `double`, `REAL`, `DOUBLE PRECISION` for an amount.** They are binary fractions, so
  `0.1` is not stored as `0.1`, sums drift and an amount read back is not equal to the amount
  written. `NUMERIC` keeps the decimal exactly; unconstrained `NUMERIC` keeps whatever scale the
  value has, which LLM costs of fractions of a cent need. (In-memory calculations that are not
  stored, such as the price chart's `double` closes, are not covered.)
- **No `MONEY`.** Its scale and its text form follow the database's `lc_monetary`, and the currency
  is not stored; the currency goes into the column name (`COST_USD`).
- **`JSONB`, not `JSON`.** `JSON` stores the text and only validates it; `JSONB` can be indexed and
  queried. Opaque documents stay `TEXT` (above).
- **No `@Lob` or `OID`.** On PostgreSQL Hibernate maps a `@Lob` to a large object, stored outside the
  row, not deleted with it and readable only inside a transaction. `BYTEA` is stored in the row.
- **A duration is not a number.** With the unit only in the column name, every mapper converts it;
  `INTERVAL` says what the value is in `psql`, in a migration and in the entity, and Hibernate maps
  it to `Duration` directly ([Time values](#time-values)).

- **IDs are embeddables, not converted.** JPA does not apply an `AttributeConverter` to an `@Id`
  (Jakarta Persistence 3.2, §3.9). The core records cannot be the embeddables themselves, since the
  core has no JPA. MapStruct maps `UserId` ↔ `UserIdEmbeddable` by their `value`.
- **No enum is stored as text.** The database knows the allowed values, and a value Java does not
  know fails on write instead of on read. The labels are the constant names (`ANALYSIS_READ_ALL`),
  even where the API uses another form (`Permission#key()`, `analysis:read:all`), so no converter is
  needed.
- **An enum array carries a SQL cast.** Hibernate binds the array of an enum as `varchar[]`, which
  PostgreSQL rejects for a column of an enum-array type, so the first insert would fail even though
  `ddl-auto=validate` passes. `@ColumnTransformer(write = "cast(? as \"<DOMAIN>\".\"<ENUM_TYPE>\"[])")` on the
  field casts the bound value, with the type qualified by the domain's schema. It is the one SQL fragment allowed in production code: it is a column
  write expression inside the mapping, not a query, so the plain-SQL rule above does not cover it.
  `enums_are_not_stored_as_text` fails an enum array without it.
- **Arrays for value sets, join tables for references.** An array is read with its row, with no
  extra query and no entity graph. But an array element cannot have a foreign key, so a set of IDs
  of another aggregate (`USER_ROLES`) stays a join table: `USER_ROLES_ROLE_ID_FK` is what keeps a
  role that is still assigned from being deleted.
- **Aggregates refer to each other by ID.** Loading a user never loads its roles.

Entities are classes, as JPA needs: a public no-arg constructor, accessors for MapStruct, and no
logic at all ([No behaviour](#no-behaviour-in-the-persistence-layer)). Entities do not
override `equals` / `hashCode`; adapters compare domain records, never entities. The ID embeddables
do, by `value`, and are `Serializable`, as JPA requires of an `@EmbeddedId`.

### Time values

**Why not `LocalDateTime` / `TIMESTAMP`.** A `LocalDateTime` is a wall-clock reading without a zone:
`2026-10-28T09:30` is a different moment in Istanbul, New York and UTC. A `TIMESTAMP` column stores
the same reading, and PostgreSQL converts it with the session's `TimeZone` whenever it is compared
with a `TIMESTAMPTZ` or `now()`. So the moment a row stands for depends on the zone of whoever wrote
it and of whoever reads it: the JVM's default zone, the container's zone, the database's setting.
Nothing in this codebase has the meaning "a wall-clock time in a zone known from context": every
timestamp is a moment (an event happened, a lock ends), and the trading day is a date with no time.
A value that needs a wall-clock reading stores what it means instead:

- a moment and the zone it was seen in: `Instant` on `TIMESTAMPTZ` plus a `TEXT` column with the
  zone ID (`Europe/Istanbul`);
- a recurring local time ("the market opens at 09:30 exchange time"): `LocalTime` on `TIME` plus the
  zone ID, or `LocalDate` + `LocalTime` when it is on one date.

An exception for one column is justified when (a) the value comes from a source that gives a local
date-time and its zone cannot be known, so converting it to an `Instant` would invent a zone; or
(b) it is a future wall-clock event years ahead in a zone whose daylight saving rules may change,
and its moment must follow those rule changes (then `LocalDateTime` on `TIMESTAMP` plus a zone ID
column). An exception is never silent: this document lists the column and its reason, and
`ColumnTypeCheck` and the ArchUnit entity rule get an explicit exemption naming that table, column
and field. There is none today.

**Durations on `INTERVAL`.** Checked against Hibernate ORM 7.4 and this repository's settings, which
set no `hibernate.type.*` property:

- `DurationJavaType` asks for the JDBC type in `hibernate.type.preferred_duration_jdbc_type`, whose
  default is `SqlTypes.DURATION`, with the DDL type `NUMERIC`: a plain `Duration` field is stored as
  nanoseconds in a `numeric(21)`, and `ddl-auto=validate` rejects it on an `INTERVAL` column.
- `@JdbcTypeCode(SqlTypes.INTERVAL_SECOND)` on the field selects the PostgreSQL dialect's interval
  JDBC type, which binds and reads a `PGInterval`. The column in the migration is a plain
  `INTERVAL`.
- It is set per field and not by the global property, like `@JdbcTypeCode(SqlTypes.NAMED_ENUM)`: it
  is visible where the field is, it needs no second copy in `jpa-test.properties`, and ArchUnit
  checks it (`durations_map_to_interval`).
- `INTERVAL` keeps microseconds, like `TIMESTAMPTZ`; finer `Duration` values are rounded. A duration
  column holds seconds only: never write a month or year interval (`'1 month'`) into it, since a
  month has no fixed length and the value would not convert to a `Duration`.

**Time zone rules.**

- Every stored moment is UTC. `TIMESTAMPTZ` stores UTC whatever the session's zone, and Hibernate
  binds an `Instant` as a UTC timestamp, so neither the JVM's default zone nor the database's
  `TimeZone` setting changes a stored value. No `hibernate.jdbc.time_zone` is set, and none is
  needed.
- A date has no zone. A date derived from "now" takes the zone of the one `Clock` bean
  (`Clock.systemUTC()`): `LocalDate.now(clock)`, so "today" changes at midnight UTC
  (`AnalysisService` validates the trade date that way).
- In the REST API an `Instant` is ISO-8601 in UTC with `Z` (OpenAPI `format: date-time`) and a
  `LocalDate` is `YYYY-MM-DD` (`format: date`); the UI shows a moment in the viewer's zone and a date
  as it is (`useLabels`, `PriceChart`).
- `TIMESTAMPTZ` and `INTERVAL` keep microseconds and round finer values, so a value that is compared
  after it was read back is cut to microseconds before it is saved (`ClockDateTimeProvider`), or to
  the precision of its source (`Analysis#millis` for imported runs).

## Repositories and adapters

- **Upsert** is `repository.save(entity)`: an entity with an assigned ID is merged (insert or
  update). A column that must keep its first value is `@Column(updatable = false)`. `USERS.CREATED_AT`
  is kept by `@CreatedDate` and the load-and-copy save of `JpaUserRepositoryAdapter`;
  `updatable = false` stays on it as a guard. The entity carries a `@Version`, so a `null` version
  persists (an existing ID fails) and any other version is merged and checked against the stored one
  ([Optimistic locking](#optimistic-locking)).
- **Insert only**: an entity whose insert must fail on an existing ID implements `Persistable` with
  a `@Transient` "new" flag, so `save` is a `persist` (`AnalysisEntity`).
- **Updates of a managed entity** load it in a `@Transactional` adapter method, compare the
  record's version with the entity's, and copy the whole record onto it with the mapper's
  `void map(<Record> source, @MappingTarget <X>Entity target)` overload, which ignores only the ID,
  the version and the audit fields. The adapter ends with `saveAndFlush`
  (`JpaAnalysisRepositoryAdapter#update`). It does not choose which fields to copy: the core
  builds the complete record ([No behaviour](#no-behaviour-in-the-persistence-layer)).
- **A write that must reach the database in the call** ends with `repository.saveAndFlush(entity)`,
  never a `save` (or a change to a managed entity) followed by a separate `repository.flush()`: one
  call, and the returned entity is the one to map. For a managed entity it is a merge onto itself
  followed by the flush.
- **A constraint error that the port promises** surfaces in the call: `saveAndFlush` inside
  `@Transactional`. With JPA, Spring's exception translation yields a
  `DataIntegrityViolationException` for unique and foreign-key violations alike. An adapter whose
  port promises `DuplicateKeyException` translates it: it walks the cause chain for a Hibernate
  `ConstraintViolationException` of kind UNIQUE and rethrows `DuplicateKeyException`
  (`JpaUserRepositoryAdapter#save`). Move that helper to `:backend:library:persistence` once a
  second adapter needs it.
- **No N+1 queries**: a finder of an entity with an `@ElementCollection` carries
  `@EntityGraph(attributePaths = "…")`.
- **Read methods that map entities** are `@Transactional(readOnly = true)`, so a lazy collection
  never escapes a closed session (`spring.jpa.open-in-view=false`).
- **Lists with a limit** use `findBy(spec, q -> q.sortBy(…).limit(n).all())`: one query, no
  `COUNT`. A `Page` would add a count the port never needs.
- **Index-friendly lookups**: a case-insensitive lookup is JPQL `lower(u.username) = lower(:username)`,
  matching the `LOWER(...)` unique index. A derived `IgnoreCase` method would use `upper(...)` and
  miss it.

## Timestamps: domain facts and audit fields

**A timestamp is a domain fact when the domain gives it its value or decides with it**: it can
differ from the time of the write, or a rule or ordering in the core uses it. Then the core sets it
from the injected `java.time.Clock`. **Otherwise it is an audit field**: it records when the row was
written, and Spring Data JPA auditing sets it (`@CreatedDate`, `@LastModifiedDate`).

| Column | Kind | Why |
|---|---|---|
| `ANALYSES.CREATED_AT` | Domain fact | An imported run takes the start time of the original run, and recovery orders queued analyses by it. Set by the analysis core from the `Clock` |
| `ANALYSES.VISIBILITY_CHANGED_AT` | Domain fact | When the owner last made the analysis public or private. Set by the analysis core from the `Clock` when the visibility changes; a run update never touches it |
| `USERS.CREATED_AT` | Audit field (`@CreatedDate`) | When the row was inserted; no rule reads it |
| `USERS.UPDATED_AT` | Audit field (`@LastModifiedDate`) | When the row was last written; no rule reads it |
| `USERS.LAST_LOGIN_AT` | Domain fact | When the user last logged in successfully. It is shown to admins and is not the time of the write; set by the identity core from the `Clock` on a successful login |
| `PRESETS.UPDATED_AT` | Audit field (`@LastModifiedDate`) | When the preset was last saved. It is shown to the user, but it only records the write |

- **One `Clock` bean.** `TradingPlatformApplication` defines `Clock.systemUTC()`; cores and adapters
  inject `java.time.Clock`, which is neither a persistence nor a Spring type, so the core rule holds.
  A test passes a fixed clock instead of calling `Instant.now()`.
- **`ClockDateTimeProvider`** (`:backend:library:persistence`) feeds auditing from that `Clock`,
  truncated to microseconds, which `TIMESTAMPTZ` keeps: the value returned from `save` equals the one
  read back later. `JpaAuditingConfiguration` enables auditing with it.
- **Every entity with an audit field** has `@EntityListeners(AuditingEntityListener.class)`.
- **The records keep audited fields for reading.** `Preset.updatedAt`, `User.createdAt` and
  `User.updatedAt` are `null` on a record the core builds before its first save, and set on every
  record a port returns: `save` returns the stored record, mapped from the entity after the flush.
- **The mappers ignore audited fields** (`@Mapping(target = "…", ignore = true)`): an adapter never
  writes one from the domain.
- **Presets** are saved with `saveAndFlush` (a merge). The incoming entity has `updatedAt == null`,
  so the row is always dirty and every save sets `UPDATED_AT`, also with unchanged content.
- **Users** are not merged: a merge would copy the incoming `createdAt == null` onto the managed
  entity. `JpaUserRepositoryAdapter#save` loads the managed entity by ID. If it exists, the mapper copies
  the domain fields and role IDs onto it and the adapter clears `updatedAt` (an audit field, so
  persistence owns it), so the flush always updates the row and auditing sets the time. If not, it
  persists the new entity.
- **`@CreatedBy` / `@LastModifiedBy`** are the way to record who wrote a row. They need
  authentication and new columns, so they are added with the login, not before.

## Optimistic locking

A write based on a stale copy of a row fails instead of overwriting a newer one.

- **A `VERSION BIGINT NOT NULL DEFAULT 0` column** on every table that is updated in place
  (`ANALYSES`, `PRESETS`, `USERS`, `ROLES`, `ANALYSIS_DEFAULTS`), and `@Version @Column(name = "VERSION")
  Long version` on its entity. A wrapper type, so Spring Data treats `version == null` as new. A
  collection table (`USER_ROLES`) has no column: Hibernate increments the owning row's version when
  the collection changes.
- **The version is a field of the domain record** (`Long version` on `Analysis`, `Preset`, `User`,
  `Role`): `null` on a record the core builds before its first save, set on every record a port
  returns. Persistence owns it: the core copies it through its transitions and never changes it.
  It travels through the core, not only the adapter, because the races to catch are between a read
  in one call and a write in a later one; a check inside the adapter's own transaction would cover
  only the milliseconds between its read and its write. A plain `Long` keeps persistence types out
  of the core.
- **The port promises** (proved by each adapter's stale-write test): a record whose version differs from the
  stored row's fails with `org.springframework.dao.OptimisticLockingFailureException` and leaves the
  row unchanged; a `null` version means insert, so it fails on an existing ID too. Spring's
  exception translation already yields `ObjectOptimisticLockingFailureException` (a subclass) for
  Hibernate's stale-state errors.
- **Writes return the stored record**, with its new version, so a caller never keeps an outdated
  one. `insert` stays `void`.
- **How the adapters check it**:
  - Merged entities (`JpaPresetRepositoryAdapter`, `JpaRoleRepositoryAdapter`,
    `JpaAnalysisDefaultsRepositoryAdapter`): `saveAndFlush`; Hibernate rejects a detached entity whose
    version differs from the stored one. `ANALYSIS_DEFAULTS` is a one-row table with the fixed ID
    `DEFAULTS`, so a `null` version on the existing row (and the second of two concurrent first
    inserts) hits the primary key and fails with `DataIntegrityViolationException`; the adapter
    does not translate it, the service maps it and `OptimisticLockingFailureException` alike.
  - Managed entities (`JpaUserRepositoryAdapter#save`, `JpaAnalysisRepositoryAdapter#update`): the adapter loads the entity, compares the incoming
    version with the entity's and throws `OptimisticLockingFailureException` on a mismatch (a `null`
    version included, and a missing row with a non-null version: it was deleted meanwhile), because
    JPA forbids changing the version of a managed entity. It then has the mapper copy the record
    onto the entity ([Updates of a managed entity](#repositories-and-adapters)) and calls
    `saveAndFlush`; the `UPDATE … WHERE VERSION = ?` covers the window between the load and the
    flush. The compare is a private helper per adapter, moved to `:backend:library:persistence`
    once a third needs it.
- **The services translate it** where they call a write: a domain error code `CONCURRENT_UPDATE`
  (`AnalysisError`, `SettingsError`, `IdentityError`) with the ID as parameter, and the BFF maps it
  to HTTP 409 (`concurrent_update`). A domain whose ports promise the exception but no service
  writes yet gets its code with the first service that writes.
- **Where the API exposes a write**, the request carries the version (`SavePresetRequest.version`,
  optional: without it the write applies to what is stored), and the frontend sends the one it read.

## Configuration

In `artifact/backend/src/main/resources/application.properties`:

| Property | Value | Why |
|---|---|---|
| `spring.jpa.hibernate.ddl-auto` | `validate` | Flyway owns the schema |
| `spring.jpa.open-in-view` | `false` | No session held open for the web request |
| `spring.jpa.show-sql` | `false` | No SQL in the log |
| `spring.jpa.hibernate.naming.physical-strategy` | `org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl` | Spring Boot's default strategy lower-cases every name, quoted ones too |
| `spring.jpa.properties.hibernate.globally_quoted_identifiers` | `true` | The uppercase names in `@Table` / `@Column` reach PostgreSQL quoted, as written |

The adapter tests load the same JPA settings from `jpa-test.properties` in the test fixtures of
`:backend:library:persistence`. Keep the two in sync. The application's Spring Boot tests run on the
real file, so a drift shows up there.

## Shared persistence code

`:backend:library:persistence` holds technical persistence code that more than one adapter needs.
Like every shared library, it holds no domain type and no business rule
([package structure](backend-java-package-structure.md#shared-libraries)):

- **Main source set**: `JpaAuditingConfiguration` and `ClockDateTimeProvider`
  ([Timestamps](#timestamps-domain-facts-and-audit-fields)). A base type that a second adapter needs
  (an insert-only `Persistable` base, a generic `AttributeConverter`, a `@NoRepositoryBean` base
  repository) moves here, never copied. There is no `@MappedSuperclass` for timestamps: `PRESETS`,
  `ANALYSES` and `USERS` do not share their timestamp columns, and inheritance would only couple
  them.
- **Test fixtures** (Gradle's `java-test-fixtures`): the shared test code of the persistence
  adapters (`@JpaAdapterTest`, `TestDatabaseConfiguration`, `MutableTestClock`, the abstract
  `DomainPersistenceConventionsTest` and the checks it delegates to, see [Tests](#tests)), used with
  `testImplementation(testFixtures(project(":backend:library:persistence")))`.
  Gradle keeps test fixtures off every main classpath, and the ArchUnit tests do not import them
  (`DoNotIncludeTestFixtures`).

## Tests

- Every repository is tested against PostgreSQL (Testcontainers), through its port.
- **`@JpaAdapterTest`** (test fixtures) wires Hibernate, Spring Data JPA repositories and
  transactions as in the application, with `jpa-test.properties`.
  - **The database** comes from `TestDatabaseConfiguration`, which `@JpaAdapterTest` imports (so do
    the application's `@SpringBootTest` classes). It holds a `@Bean @ServiceConnection`
    `PostgreSQLContainer`: Spring Boot turns it into the context's `JdbcConnectionDetails`, and
    `DataSourceAutoConfiguration` builds the Hikari pool from them, as in production. No test
    declares a `DataSource` or `spring.datasource.*`. A plain `@SpringJUnitConfig` context does not
    apply `spring.factories` initializers, so a `ContextCustomizerFactory` of the test fixtures
    (`TestcontainersLifecycleContextCustomizerFactory`) applies Boot's
    `TestcontainersLifecycleApplicationContextInitializer` to every `@JpaAdapterTest` class: it
    starts the container before the pool connects and stops it when the context closes.
  - **Why a container per context.** Each context has a database of its own with no custom code, so
    test classes never see each other's rows, and the migration tests' Flyway histories (with the
    seed version) cannot clash with the domain's own Flyway in another context. It was the
    developer's choice in review over one container with a database created per context. The cost is
    a container start per context (a few seconds each). The reuse flag is not used.
  - **`PostgresTestContainer`** stays for the catalog checks that run outside Spring
    (`DomainPersistenceConventionsTest`, `DomainMigrationIsolationCheck`, `DatabaseNamingCheckTest`,
    `ColumnTypeCheckTest`): they need many empty databases, so it is one container per JVM and a fresh database per check.
    It also holds the image tag that `TestDatabaseConfiguration` uses.
  - **The migrations** come from the domain's own `<Domain>PersistenceConfiguration`, which the
    component scan picks up: its Flyway bean migrates before Hibernate validates, as in the
    application.
  - The test's own `Config` provides `@AutoConfigurationPackage`, which keeps the entity and
    repository scan in the module, and a `@ComponentScan` of its adapter and mappers.
  - The catalog checks that run without a Spring context take a `PGSimpleDataSource` on a fresh
    database of the same container.

  It also imports `JpaAuditingConfiguration` and a `MutableTestClock` as the `Clock` bean (a fixed
  start instant, `set(Instant)` and `advance(Duration)`), so every adapter test is wired as the
  application is, with a time it controls. Audited columns are asserted against that clock, on insert
  and on update.

  Each module's test therefore also validates its entities against its migrations.
- **No test-managed transaction.** No repository test is `@Transactional`, and `@DataJpaTest` is not
  used. Every port call runs in its own transaction as in production, so a read after a write goes
  to the database, not to the persistence context. Otherwise "creation time kept" or "duplicate
  username fails" could pass without the database ever seeing the statement.
- **No `JdbcClient` in tests either.**
  - Checks go through the ports and the package-private repositories. The exception is the catalog
    checks of the conventions test (`DatabaseNamingCheck`, `DomainMigrationIsolationCheck`,
    `ColumnTypeCheck`; see [database naming](backend-database-naming.md)): the catalog has no
    entities, so they read it with plain JDBC (`java.sql`) through `CatalogQueries`.
    `org.springframework.jdbc` stays banned.
  - That a column type fits its entity field is covered by `ddl-auto=validate`; that the column type
    is one of [Mapping domain types](#mapping-domain-types) is covered by `ColumnTypeCheck`.
  - A migration test seeds old-form rows with a test-only Flyway migration in an extra location of
    its own (under `src/test/resources`), between the real versions. Its own `Flyway` bean lists both locations, and
    the scan leaves out the domain's `*PersistenceConfiguration` (`V2SettingsVersionMigrationTest`).
- **A stale write per entity**: each repository test reads a record twice, writes the first copy
  (the version rises by one), then writes the stale second copy and expects
  `OptimisticLockingFailureException`; a read afterwards returns the first write unchanged. A new
  record starts at version 0, and saving a `null`-version record with an existing ID fails.
- **`DomainPersistenceConventionsTest`** (abstract, test fixtures): each domain with persistence
  extends it once, naming its configuration class, its schema and its Flyway bean method, so it
  checks the domain's real configuration. Its five tests:
  - `entitiesAreMappedToTheDomainSchema` (ArchUnit, `EntitySchemaRule`): every `@Entity` has
    `@Table(schema = …)` of the domain, every `@CollectionTable` / `@JoinTable` too, and every
    quoted name in a `columnDefinition` or `@ColumnTransformer` is qualified with the domain's
    schema. It fails when the package holds no entity;
  - `migrationsStayInTheDomainSchema` (`DomainMigrationIsolationCheck`): migrates the domain alone in
    a fresh database, with a decoy default schema, so an unqualified `CREATE` lands in the decoy and
    is reported, and a reference to another domain fails because that schema does not exist; the
    catalog must then hold every object in the domain's schema and no other schema;
  - `theDomainFlywayCreatesTheSchemaWithItsHistory`: the domain's Flyway bean creates the schema
    with its `FLYWAY_SCHEMA_HISTORY` and at least one table, and `public` holds no history table;
  - `namesFollowTheConvention` (`DatabaseNamingCheck`): the naming rules, on the domain's schema;
  - `columnTypesFollowTheConvention` (`ColumnTypeCheck`): an allowlist on the migrated schema's base
    tables. A column passes when its type is `text`, `bool`, `int4`, `int8`, `numeric`, `date`,
    `time`, `timestamptz`, `interval`, `jsonb`, `bytea` or an enum type, or a one-dimensional array
    of one of these. Any other type, an identity column and a default that calls `nextval(` are
    reported, one line each, with the replacement for the known ruled-out types (`column "DUE" of
    table "X"."Y": timestamp without time zone, use TIMESTAMPTZ (Instant)`). Flyway's history table
    is exempt: Flyway creates it with `varchar` and `timestamp` columns.
- On a Podman machine (macOS, Windows), the build points Testcontainers' Ryuk at the socket inside
  the machine's VM (`build-logic`, `tradinganalysisplatform.java-library`), so the tests run on
  Docker and Podman alike without local settings.

## Where it is checked

The ArchUnit rules are in
[`PersistenceArchitectureTest`](../../artifact/backend/src/test/java/tr/girgin/backend/trading/analysis/platform/PersistenceArchitectureTest.java),
except `domain_core_does_not_depend_on_infrastructure`, which is in `ArchitectureTest`.


| Rule | Check |
|---|---|
| No `org.springframework.jdbc`, `java.sql`, `javax.sql` in production code (`DataSource` allowed in `*PersistenceConfiguration`) | `PersistenceArchitectureTest.production_code_does_not_use_plain_sql` |
| No `org.springframework.jdbc` in test code | Checkstyle `IllegalImport` (`config/checkstyle/checkstyle.xml`) |
| No native query | `PersistenceArchitectureTest.no_native_queries` |
| No separate `repository.flush()`: writes end with `saveAndFlush` | `writes_use_save_and_flush` |
| Entities, embeddables, converters in `adapter.<port>.entity`, and nothing else there | `entities_live_in_entity_packages`, `entity_packages_hold_only_entities` |
| Spring Data repositories next to their adapter | `spring_data_repositories_live_in_persistence_roots`, `port_package_roots_hold_only_adapters` |
| Suffixes `Entity`, `Embeddable`, `AttributeConverter`, `JpaRepository` | `persistence_classes_are_named_by_kind` |
| Enums as PostgreSQL enum types or arrays, never text; an enum array carries its `@ColumnTransformer` cast | `enums_are_not_stored_as_text` |
| An entity with an auditing field has `@EntityListeners(AuditingEntityListener.class)` | `audited_entities_have_the_auditing_listener` |
| Every entity has a `@Version` field | `entities_have_a_version` |
| Production code uses no `LocalDateTime`, `OffsetDateTime`, `ZonedDateTime`, `OffsetTime`, `java.util.Date`, `Calendar` or `TimeZone` | `production_code_uses_only_the_time_types_of_the_convention` |
| Persistent fields of entities and embeddables use only the Java types of [Mapping domain types](#mapping-domain-types); no `@Lob` | `entity_fields_use_the_types_of_the_convention` |
| A `Duration` field carries `@JdbcTypeCode(SqlTypes.INTERVAL_SECOND)` | `durations_map_to_interval` |
| The core has no persistence dependency | `domain_core_does_not_depend_on_infrastructure` |
| Entities match their migrations (column types and names; nullability is not compared) | `ddl-auto=validate` in the adapter tests and the Spring Boot tests |
| A column mapping does not set `nullable`; `NOT NULL` lives in the migration only | Checkstyle `TAP-P1` (`config/checkstyle/checkstyle.xml`) |
| Entities mapped to the domain's schema, types qualified | `entitiesAreMappedToTheDomainSchema` of the domain's `<D>PersistenceConventionsTest` |
| Migrations create everything in the domain's schema, qualify every name, reference no other domain | `migrationsStayInTheDomainSchema`, `theDomainFlywayCreatesTheSchemaWithItsHistory` |
| Names follow [database naming](backend-database-naming.md), the schema name included | `namesFollowTheConvention` |
| Every column has one of the column types of [Mapping domain types](#mapping-domain-types); no identity or `SERIAL` column | `columnTypesFollowTheConvention` |
| An entity declares only accessors of its own fields, overrides of a supertype's methods and JPA lifecycle callbacks; its constructors only set fields | `PersistenceArchitectureTest.entities_hold_only_state` |
| An adapter in `adapter.persistence` sets no field of an entity except an audit field; the mapper does | `persistence_adapters_write_entities_only_through_mappers` |
| Both rules fail on a violation | `PersistenceBehaviourRulesTest`, against fixtures of a made-up domain (`domain.sample.adapter.persistence`) |
| Each of those checks fails on a violation | The library's `EntitySchemaRuleTest`, `DomainMigrationIsolationCheckTest`, `DatabaseNamingCheckTest`, `ColumnTypeCheckTest` and `SamplePersistenceConventionsTest`, against fixtures of a made-up domain |
| A domain with persistence (an `@Entity` or a migration) has a conventions test | `:backend:domainPersistenceTestsCheck` (part of `:backend:check`, `mise run build` and `mise run check`) |
| Only `<Domain>PersistenceConfiguration` is a `@Configuration` in a domain adapter, in `adapter.persistence` | `ArchitectureTest.domain_adapter_configurations_are_persistence_configurations` (`adapter_components_implement_an_outbound_port` and `port_package_roots_hold_only_adapters` only exempt it) |
