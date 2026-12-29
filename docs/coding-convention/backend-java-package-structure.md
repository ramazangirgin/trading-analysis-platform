# Backend: Java package structure

Where each kind of class lives in the Spring Boot backend (`artifact/backend`), and which ArchUnit
rule in [`ArchitectureTest`](../../artifact/backend/src/test/java/tr/girgin/backend/trading/analysis/platform/ArchitectureTest.java)
guards it (the persistence and shared-library rules: in
[`PersistenceArchitectureTest`](../../artifact/backend/src/test/java/tr/girgin/backend/trading/analysis/platform/PersistenceArchitectureTest.java),
the orchestration rules: in
[`OrchestrationArchitectureTest`](../../artifact/backend/src/test/java/tr/girgin/backend/trading/analysis/platform/OrchestrationArchitectureTest.java)).
The rule names below are the field names in those classes.

## Modules

The backend is a modular monolith: a BFF in front of hexagonal domains, plus `orchestration` for use
cases spanning several domains. Every box is a Gradle subproject, so the classpath enforces the
dependencies between modules first and `ArchitectureTest` second.

All packages start with `tr.girgin.backend.trading.analysis.platform` (written `…` below).

| Gradle project | Root package | Holds |
|---|---|---|
| `:backend:bff:api` | `….bff.controller.api` | REST/SSE controllers, delegate interfaces, web DTOs: the endpoints' shape, no logic |
| `:backend:bff:impl` | `….bff.delegate.impl` | Delegate implementations, their mappers and the security configuration |
| `:backend:orchestration` | `….orchestration` | Use cases spanning several domains, one sub-package per feature |
| `:backend:domain:<d>:core` | `….domain.<d>.core` | The domain: model, ports, services |
| `:backend:domain:<d>:adapter` | `….domain.<d>.adapter` | Outbound adapters, one sub-package per port |
| `:backend:library:<library>` | `….library.<library>` | A shared library: technical code only, no domain type ([Shared libraries](#shared-libraries)) |
| `:backend` | `…` | `TradingPlatformApplication` and the application-wide `Clock` bean; assembles the modules at runtime |

Domains: `analysis`, `report`, `catalog`, `settings`, `identity`.

## Package layout

```
bff/controller/api/
  *ApiController, *ApiDelegate     controllers and the delegate interfaces they call
  error/                           ApiException, ApiExceptionHandler
  config/                          web configuration (SpaWebConfig)
  model/                           web DTOs (*Dto, *Request)
bff/delegate/impl/
  *ApiDelegateImpl                 delegate implementations: call inbound ports, map
  mapper/                          DTO <-> domain mappers and their scalar converters
  mapper/error/                    *ExceptionToResponseEntityMapper
  error/                           DomainExceptionHandler: answers the domains' exceptions
  config/                          security configuration: SecurityConfig, its filters and its
                                   401/403 handlers; SessionEventStreams, the registry that ties
                                   open event streams to their session
domain/<d>/core/
  model/                           value types, records, enums
  exception/                       *Exception and their error-code enums (*Error)
  inbound/                         *Port interfaces only; the types they take and return are in model/
  outbound/<port>/                 *Port interfaces and the interfaces they exchange; their data types are in model/
  service/                         @Service beans named *Service holding the domain's behaviour,
                                   package-private; they implement the inbound ports
  config/                          @ConfigurationProperties records
domain/<d>/adapter/
  <port>/                          one package per outbound port, e.g. persistence, runner
    *Adapter                       the adapter(s) implementing the port: the package root only
    *JpaRepository                 Spring Data repositories, next to their adapter (persistence only)
    <Domain>PersistenceConfiguration   the domain's schema and Flyway bean (persistence only)
    migration/ (resources)         the domain's Flyway migrations, V<n>__<change>.sql (persistence only)
    entity/    *Entity, *Embeddable, *AttributeConverter   JPA table shapes (backend-java-persistence.md)
    json/      *Json, ...          JSON shapes read or written by the adapter
    spec/      ...                 data handed to an external process (RunnerSpec)
    mapper/    *To*Mapper          MapStruct mappers for this port
    support/   ...                 helpers: clients, file tails, Spring conditions
orchestration/<feature>/
  *UseCase                         concrete Spring beans (@Service) holding the logic, no interface
                                   and no service/ package; their helper beans next to them
  model/                           composite models: types combining data of several domains
                                   (AnalysisView)
  config/                          @ConfigurationProperties records
library/<library>/                 a shared library, one kind of technical code; its README.md says
                                   what it holds
```

A module's root package (`….bff`, `….domain.<d>`, `….domain.<d>.core`, `….domain.<d>.adapter`,
`….orchestration`, `….library`) holds only its `package-info.java`. A library's own root
(`….library.mapper`) holds its classes directly, since a library is one kind of class, and so does
an orchestration feature's root (`….orchestration.<feature>`): its use cases and their helper beans.

Today's adapter packages:

| Package | Root | Sub-packages |
|---|---|---|
| `domain.analysis.adapter.credentials` | `EnvFileCredentialsAdapter` | |
| `domain.analysis.adapter.eventline` | `RunnerOutputLineParser` (shared, see below) | `json`, `mapper` |
| `domain.analysis.adapter.eventstore` | `JsonlEventStoreAdapter` | `mapper` |
| `domain.analysis.adapter.persistence` | `JpaAnalysisRepositoryAdapter`, `AnalysisJpaRepository`, `AnalysisPersistenceConfiguration` | `entity`, `mapper` |
| `domain.analysis.adapter.runlog` | `RunLogFileAdapter` | |
| `domain.analysis.adapter.runner` | `ProcessRunnerAdapter`, `DockerRunnerAdapter` | `spec`, `mapper`, `support` |
| `domain.catalog.adapter.runner` | `TaRunnerEngineInfoAdapter`, `DockerEngineInfoAdapter` | `json`, `mapper`, `support` |
| `domain.identity.adapter.password` | `DelegatingPasswordHasherAdapter` | |
| `domain.identity.adapter.persistence` | `JpaRoleRepositoryAdapter`, `JpaUserRepositoryAdapter`, `RoleJpaRepository`, `UserJpaRepository`, `IdentityPersistenceConfiguration` | `entity`, `mapper` |
| `domain.report.adapter.datadir` | `FileSystemDataDirAdapter`, `FileSystemDataDirWatchAdapter` | `json` |
| `domain.report.adapter.history` | `JsonRunHistoryAdapter` | |
| `domain.report.adapter.prices` | `CsvPriceCacheAdapter` | |
| `domain.settings.adapter.persistence` | `JpaPresetRepositoryAdapter`, `PresetJpaRepository`, `JpaAnalysisDefaultsRepositoryAdapter`, `AnalysisDefaultsJpaRepository`, `SettingsPersistenceConfiguration` | `entity`, `mapper` |
| `domain.settings.adapter.secrets` | `DotenvSecretStoreAdapter` | |

`eventline` is the one adapter package that implements no port: it parses runner output for both
the `runner` and the `eventstore` adapters. Its root holds the parser, its entry point. Shared
packages like it are listed in `ArchitectureTest.SHARED_ADAPTER_PACKAGES`.

## Where each class kind goes

| Class kind | Place | Rule |
|---|---|---|
| Controller, delegate interface | `bff.controller.api` (root) | `controller_root_holds_only_controllers_and_delegates` |
| `ApiException`, `@RestControllerAdvice` for web errors (`ApiExceptionHandler`) | `bff.controller.api.error` | `exceptions_live_in_exception_packages`, `exception_packages_hold_only_exceptions_and_error_codes` |
| Spring Security code (filter chain, filters, entry point, access-denied handler) | `bff.delegate.impl.config`, never `bff.controller.api` | `bff_api_holds_no_security_code` |
| Permission rule of an endpoint | `@RequiresPermission` on its delegate method in `bff.delegate.impl` (the annotation and its enforcement live in `bff.delegate.impl.config`), never an annotation on a controller nor a request matcher in `SecurityConfig`; a route that needs no permission carries `@NoPermissionRequired("reason")` (also in `bff.delegate.impl.config`); the Checkstyle rule `TAP-A1` fails the build when a delegate method has neither, and `EndpointPermissionsIntegrationTest` proves it at runtime | `bff_api_holds_no_security_code`, `TAP-A1` (Checkstyle) |
| Delegate implementation `*ApiDelegateImpl` | `bff.delegate.impl` (root), nothing else there | `delegate_impls_live_at_the_delegate_root`, `delegate_root_holds_only_delegate_impls` |
| MapStruct mapper | an adapter's `…mapper` package, `bff.delegate.impl.mapper` or `library.mapper` (the shared mapper library) | `mappers_live_at_layer_boundaries` |
| Anything in a `mapper` package | is a MapStruct mapper (or its generated `*Impl`), or in `library.mapper` the shared `@MapperConfig` (`SharedMapperConfig`) and its `@MappingControl` annotation (`DeepCloneWithConversions`) | `mapper_packages_hold_only_mappers` |
| `@MapperConfig`, a `@MappingControl` annotation | `library.mapper`, so the config a mapper names can only be the shared one | `mapper_configs_live_in_the_mapper_library` |
| `@Mapper` | sets `config = SharedMapperConfig.class` (deep copy, an unmapped target property fails the compile) | `TAP-M1` (Checkstyle) |
| A mapper maps only | no `@Context` parameter: the delegate or a use case puts the data into the source object. No `expression`, `defaultExpression` or `conditionExpression`: a computed value comes from the service or use case that builds the source, a nested value through `source = "a.b"` or a typed method, an empty list from `nullValueIterableMappingStrategy` | `TAP-M2`, `TAP-M3` (Checkstyle) |
| A mapper interface with only `default` methods | a converter that another mapper uses (`uses`); the exception mappers are the exception | `hand_written_mappers_are_used_by_other_mappers` |
| `*ExceptionToResponseEntityMapper` | `bff.delegate.impl.mapper.error`, nothing else there; used only by the exception handler, never by a delegate ([REST endpoints](backend-java-rest-api.md#errors)) | `exception_mappers_live_in_mapper_error`, `mapper_error_holds_only_exception_mappers`, `exception_mappers_are_used_only_by_exception_handlers` |
| `@RestControllerAdvice` for the domains' exceptions (`DomainExceptionHandler`) | `bff.delegate.impl.error`, nothing else there | `exception_handlers_live_in_error_packages`, `bff_impl_error_holds_only_exception_handlers` |
| `@Entity` `*Entity`, `@Embeddable` `*Embeddable`, `*AttributeConverter` | `domain.<d>.adapter.<port>.entity`, nothing else there | `entities_live_in_entity_packages`, `entity_packages_hold_only_entities`, `persistence_classes_are_named_by_kind` |
| Spring Data repository `*JpaRepository` | `domain.<d>.adapter.persistence`, next to its adapter | `spring_data_repositories_live_in_persistence_roots`, `port_package_roots_hold_only_adapters` |
| Any record in an adapter | `json` or `spec` | `adapter_records_live_in_data_packages` |
| Adapter sub-packages | only `mapper`, `entity`, `json`, `spec`, `support` | `adapter_sub_packages_are_known_kinds` |
| A class in a shared library | depends on other libraries only, never on domain, BFF or orchestration code | `libraries_depend_only_on_libraries` |
| Two mappers with one simple name | none: a converter two modules need lives once, in `library.mapper` | `mappers_are_not_duplicated_across_modules` |
| Class implementing an outbound port | the root of its `adapter.<port>` package | `port_adapters_live_at_the_port_package_root` |
| Root of an `adapter.<port>` package | port implementations only (shared packages aside); the one exception is `<Domain>PersistenceConfiguration` in `adapter.persistence` | `port_package_roots_hold_only_adapters` |
| `@Configuration` in a domain adapter | `<Domain>PersistenceConfiguration`, in `domain.<d>.adapter.persistence`, nowhere else | `domain_adapter_configurations_are_persistence_configurations` (`adapter_components_implement_an_outbound_port` only exempts it) |
| `*UseCase` | the root of `orchestration.<f>` only: a domain's inbound interface is a `*Port` | `use_cases_live_in_orchestration_feature_roots` |
| `*Port` | `domain.<d>.core.inbound` or `domain.<d>.core.outbound` | `ports_live_in_port_packages` |
| Interface a domain service implements | in `domain.<d>.core.inbound` and named `*Port` | `domain_services_implement_inbound_ports` |
| Orchestration `*UseCase` | a concrete class annotated `@Service`, not an interface: it has a single implementation and no outbound port of its own, so an interface would add nothing | `orchestration_use_cases_are_concrete_beans` |
| `*Service` | `…service` | `services_live_in_service_packages` |
| Anything in a domain core's `service` package | a `@Service` bean named `*Service`: no static helper class, no model | `service_packages_hold_only_services` |
| Anything in a domain core's `inbound` or `outbound` package | an interface: the types a port takes or returns are models | `port_packages_hold_only_interfaces` |
| Anything in `domain.<d>.core.model`, `orchestration.<f>.model` or `bff.controller.api.model` | not an interface (a sealed interface is one too) | `model_packages_hold_no_interfaces` |
| Model types: classes in `domain.<d>.core.model`, `orchestration.<f>.model` and `bff.controller.api.model` | pure data: only record accessors, `equals`, `hashCode`, `toString`, `values`, `valueOf` and an enum's field accessor, all generated or trivial; constructors call nothing but the super constructor. `PasswordHash` is the one class named by the rule, since its hand-written `toString` masks the hash | `models_are_data` |
| Exception (anything `Throwable`) | `domain.<d>.core.exception` or `bff.controller.api.error` | `exceptions_live_in_exception_packages` |
| Error-code enum `*Error` | `domain.<d>.core.exception`, next to its exception | `error_codes_live_next_to_their_exception` |
| Domain core sub-packages | only `inbound`, `outbound`, `service`, `model`, `exception`, `config` | `domain_core_sub_packages_are_known_kinds` |
| Top-level class in `domain.<d>.core.config` | annotated `@ConfigurationProperties` | `domain_core_config_packages_hold_only_configuration_properties` |
| Orchestration feature sub-packages | only `model`, `config`: no `inbound`, which always means a domain's ports | `orchestration_feature_sub_packages_are_model_or_config` |
| Top-level class in the root of `orchestration.<f>` | a Spring bean (`@Component`, `@Service`): a `*UseCase` or its helper bean; properties go to `config`, composite models to `model` | `orchestration_feature_roots_hold_only_beans` |
| Top-level class in `orchestration.<f>.config` | annotated `@ConfigurationProperties` | `orchestration_config_packages_hold_only_configuration_properties` |
| Class annotated `@ConfigurationProperties` | in a `config` package, anywhere in the backend | `configuration_properties_live_in_config_packages` |
| Classes in a module root package | none | `module_root_packages_hold_no_classes` |

The placement rules sit next to the dependency rules that were there before (BFF uses inbound
ports only, adapters are used only by themselves, domains are independent, only `adapter.runner`
starts processes or talks to Docker, mappers are `SourceToTargetMapper` with one `map` method, plus the `@MappingTarget` overload of a persistence mapper, ...).
The package boundary has a database side: domains are independent, so each domain's tables live in
a database schema of its own, and no migration refers to another domain's schema
([One schema per domain](backend-java-persistence.md#one-schema-per-domain)).
Domain services are used only from their own `service` package (`domain_services_are_only_used_by_themselves`).

A model holds its components only. It has no null check, defensive copy, validation or
normalization in a constructor, no secondary constructor, factory, `with*` method, `newId()`, derived
method or static helper. Whoever builds a record passes the collections it should hold; copies are
made by mappers where a mapper already builds the record, by a service otherwise, with the canonical
constructor. Four things stay on a model, each for a reason:
- the four `RoleId` constants name rows that migrations seed, and services and tests refer to them;
- `Permission.key`, which the BFF (authorities) and the database share;
- `PermissionEnumDto.key`, the JSON value of the same enum;
- the masking `toString` of `PasswordHash`: the generated one would print the hash in any log of the
  hash or of a `User`.

Rules check top-level classes, without `package-info` and without nested types (a record nested in
a `*Json` record belongs to it). Tests are not checked.

## Mapper tests

A mapper whose code MapStruct generates has no test class and no test methods of its own: the compile
fails on an unmapped target property, and the tests of the code that uses the mapper cover the rest.
Only hand-written logic in a mapper (a `default` method) is tested. No tool checks this; planning and
review do.

## Visibility

Classes stay package-private unless another package needs them. Splitting a port package into
sub-packages makes some of them public: the entities, JSON shapes, specs, support classes and the
mappers the adapter calls. The rest stays package-private: services, adapters, mappers used only by
other mappers of the same `mapper` package, `SpaWebConfig`.

`public` does not open a class to other modules: nothing compiles against an adapter or `bff.impl`
module (`:backend` only has them on its runtime classpath), and ArchUnit's
`adapters_are_only_used_by_themselves` and `bff_impl_is_only_used_by_itself` would catch it anyway.

## Shared libraries

Code that several modules need goes into a shared library, `:backend:library:<library>`, never into
a copy. `:backend:library` is a parent folder with no code of its own, like `:backend:domain`. Each
library is its own Gradle module with its own root package, so a module depends only on the
libraries it uses. Each library describes itself in a `README.md` in its folder
(`artifact/backend/library/<library>/README.md`): what it holds, who uses it, and the decisions
behind it. This document keeps the rules that hold for every library, not a list of them.

- **Technical code only, never domain logic.** A library holds generic building blocks with no
  project type, no domain concept and no business rule, one kind of code per library. It may depend
  on another library, never on anything else of the project: the classpath enforces it, and so does
  `libraries_depend_only_on_libraries`. Anything that knows about an analysis, a user, a preset or
  another domain term stays in its domain, even when two modules end up with similar code. A library
  does not name a domain anywhere, not even in its tests, fixtures or comments: its
  own tests use made-up names (see the
  [persistence library's README](../../artifact/backend/library/persistence/README.md#decision-the-library-knows-no-domain)).
  `EnumToLowerCaseNameMapper` is shared because it knows nothing about run events: the mappings that
  apply it to `RunEventType` (`qualifiedByName = "lowerCaseName"`) stay in the analysis adapter and
  the BFF.
- **One user stays local.** A generic converter that one module needs stays in that module's
  `mapper` package. Once a second module needs it, it moves to `:backend:library:mapper`. Within one
  module, a converter shared by several ports goes to `<module root>.mapper.common` (none needs to
  today).
- **Shared test code lives in test fixtures** (Gradle's `java-test-fixtures`) of the library or module
  whose code it supports. It is never copied and never put in a test-only main module. Gradle keeps
  test fixtures off every main classpath; the ArchUnit tests do not import them. Today there are
  two: the persistence library's, and the analysis core's `TestAnalyses` (`domain.analysis.core.model`),
  which builds an `Analysis` in a given state for the tests of the analysis adapter, orchestration
  and `:backend`.
- **Adding a library**: a new module under `artifact/backend/library/<library>`, with a `README.md`
  that says what it holds and who uses it, and a placement rule for its kind of class in
  `ArchitectureTest` (`library.mapper` is covered by `mapper_packages_hold_only_mappers`).

Alternatives considered for sharing code across modules:
- a `mapper.common` package per module only shares within that module;
- the domain cores have no MapStruct;
- adapters must not depend on the BFF;
- a shared MapStruct `@MapperConfig(uses = …)` would hide which converters a mapper uses; the
  shared `SharedMapperConfig` therefore carries no `uses`, and each mapper names its own converters;
- a JPA converter for `Duration` would not cover the other duplicates.

## Accepted duplicates

Code with a domain meaning is not shared between modules, since a shared module would couple
modules that are kept independent on purpose. These duplicates are accepted:

| Class | In | Why it is not shared |
|---|---|---|
| `DockerClients`, `RunnerKind` | `domain.analysis.adapter.runner.support`, `domain.catalog.adapter.runner.support` | `domains_are_independent`; both are a few lines, and the analysis copy has more (`isNoSuchContainer`). Runner support, not a generic library (yet) |
| `Rating` | `domain.analysis.core.model`, `domain.report.core.model` | `domains_are_independent`; the orchestration maps between them |

No two mappers share a simple name (`mappers_are_not_duplicated_across_modules`).

Not enforced: a maximum number of classes per package. The DTO package and the BFF mapper package
are large because the API is; the sub-package rules keep each package to one kind of class instead.
