package tr.girgin.backend.trading.analysis.platform;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.equivalentTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaConstructor;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaFieldAccess;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.lang.syntax.elements.GivenClassesConjunction;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Convert;
import jakarta.persistence.Converter;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Lob;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreRemove;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;
import java.lang.annotation.Annotation;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.hibernate.annotations.ColumnTransformer;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

// ConstantName: ArchUnit reports a rule by its field name, so rule names are snake_case sentences.
// DeclarationOrder: the package names come first, then the rules that use them, grouped by topic.
// HideUtilityClassConstructor: JUnit instantiates the test class.
@SuppressWarnings({"checkstyle:ConstantName", "checkstyle:DeclarationOrder", "checkstyle:HideUtilityClassConstructor"})
@AnalyzeClasses(
        packages = "tr.girgin.backend.trading.analysis.platform",
        importOptions = {ImportOption.DoNotIncludeTests.class, DoNotIncludeTestFixtures.class})
class PersistenceArchitectureTest {

    private static final String BASE = "tr.girgin.backend.trading.analysis.platform";
    private static final String ROOT = "tr.girgin.backend.trading.analysis.platform..";
    private static final String DOMAIN_ADAPTER_PERSISTENCE = BASE + ".domain.*.adapter.persistence";
    private static final String DOMAIN_ADAPTER_ENTITY = BASE + ".domain.*.adapter.*.entity..";
    private static final String LIBRARY = BASE + ".library..";
    private static final String PERSISTENCE_CONFIGURATION = "PersistenceConfiguration";

    // One explicit predicate: a chain of DescribedPredicate.or(...) over these matched no class at all.
    private static final DescribedPredicate<JavaClass> JPA_MAPPING = DescribedPredicate.describe(
            "JPA mapping classes",
            javaClass -> javaClass.isAnnotatedWith(Entity.class)
                    || javaClass.isAnnotatedWith(Embeddable.class)
                    || javaClass.isAnnotatedWith(MappedSuperclass.class)
                    || javaClass.isAnnotatedWith(Converter.class)
                    || javaClass.isAssignableTo(AttributeConverter.class));

    private static final Set<String> NATIVE_QUERY_METHODS = Set.of(
            "createNativeQuery",
            "createNativeMutationQuery",
            "createStoredProcedureQuery",
            "createNamedStoredProcedureQuery",
            "createStoredProcedureCall");

    private static final Set<Class<? extends Annotation>> AUDITING_ANNOTATIONS =
            Set.of(CreatedDate.class, LastModifiedDate.class, CreatedBy.class, LastModifiedBy.class);

    private static final Set<Class<? extends Annotation>> LIFECYCLE_CALLBACKS = Set.of(
            PostLoad.class,
            PrePersist.class,
            PostPersist.class,
            PreUpdate.class,
            PostUpdate.class,
            PreRemove.class,
            PostRemove.class);

    private static final Set<Class<?>> RULED_OUT_TIME_TYPES = Set.of(
            LocalDateTime.class,
            OffsetDateTime.class,
            ZonedDateTime.class,
            OffsetTime.class,
            Date.class,
            Calendar.class);

    private static final Set<Class<?>> PLAIN_FIELD_TYPES = Set.of(
            String.class,
            boolean.class,
            Boolean.class,
            int.class,
            Integer.class,
            long.class,
            Long.class,
            BigDecimal.class,
            byte[].class,
            Instant.class,
            LocalDate.class,
            LocalTime.class,
            Duration.class);

    private static final DescribedPredicate<JavaClass> JPA_FIELD_HOLDERS = DescribedPredicate.describe(
            "entities, embeddables and mapped superclasses",
            javaClass -> javaClass.isAnnotatedWith(Entity.class)
                    || javaClass.isAnnotatedWith(Embeddable.class)
                    || javaClass.isAnnotatedWith(MappedSuperclass.class));

    @ArchTest
    static final ArchRule production_code_does_not_use_plain_sql = noClasses()
            .that()
            .resideInAPackage(ROOT)
            .and()
            .haveSimpleNameNotEndingWith(PERSISTENCE_CONFIGURATION)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework.jdbc..", "java.sql..", "javax.sql..")
            .because("persistence goes through Spring Data JPA (docs/coding-convention/backend-java-persistence.md)");

    @ArchTest
    static final ArchRule persistence_configurations_only_hand_the_data_source_to_flyway = noClasses()
            .that()
            .resideInAPackage(ROOT)
            .and()
            .haveSimpleNameEndingWith(PERSISTENCE_CONFIGURATION)
            .should()
            .dependOnClassesThat(resideInAnyPackage("org.springframework.jdbc..", "java.sql..", "javax.sql..")
                    .and(not(equivalentTo(DataSource.class))))
            .because("a domain's persistence configuration takes the DataSource only to hand it to its Flyway bean;"
                    + " all other plain SQL stays banned (docs/coding-convention/backend-java-persistence.md)");

    @ArchTest
    static final ArchRule no_native_queries = classes()
            .that()
            .resideInAPackage(ROOT)
            .should(notUseNativeQueries())
            .because("a native query is plain SQL: queries are derived, JPQL or Specifications");

    @ArchTest
    static final ArchRule writes_use_save_and_flush = noClasses()
            .that()
            .resideInAPackage(ROOT)
            .should()
            .callMethodWhere(DescribedPredicate.describe(
                    "flush() of a Spring Data repository",
                    call -> call.getName().equals("flush")
                            && call.getTargetOwner().isAssignableTo(Repository.class)))
            .because("a write that must reach the database in the call is one saveAndFlush(entity)");

    @ArchTest
    static final ArchRule entities_live_in_entity_packages = classes()
            .that(JPA_MAPPING)
            .should()
            .resideInAPackage(DOMAIN_ADAPTER_ENTITY)
            .because("entities, embeddables and attribute converters are table shapes of one adapter port");

    @ArchTest
    static final ArchRule entity_packages_hold_only_entities = topLevelClasses()
            .and()
            .resideInAPackage(DOMAIN_ADAPTER_ENTITY)
            .should()
            .beAnnotatedWith(Entity.class)
            .orShould()
            .beAnnotatedWith(Embeddable.class)
            .orShould()
            .beAnnotatedWith(MappedSuperclass.class)
            .orShould()
            .beAssignableTo(AttributeConverter.class);

    @ArchTest
    static final ArchRule spring_data_repositories_live_in_persistence_roots = classes()
            .that()
            .resideInAPackage(ROOT)
            .and()
            .areAssignableTo(Repository.class)
            .should()
            .resideInAPackage(DOMAIN_ADAPTER_PERSISTENCE)
            .because("a Spring Data repository is used by its persistence adapter only, next to it");

    @ArchTest
    static final ArchRule persistence_classes_are_named_by_kind = CompositeArchRule.of(
                    classes().that().areAnnotatedWith(Entity.class).should().haveSimpleNameEndingWith("Entity"))
            .and(topLevelClasses()
                    .and()
                    .resideInAPackage(ROOT)
                    .and()
                    .haveSimpleNameEndingWith("Entity")
                    .should()
                    .beAnnotatedWith(Entity.class))
            .and(classes().that().areAnnotatedWith(Embeddable.class).should().haveSimpleNameEndingWith("Embeddable"))
            .and(classes()
                    .that()
                    .resideInAPackage(ROOT)
                    .and()
                    .areAssignableTo(AttributeConverter.class)
                    .should()
                    .haveSimpleNameEndingWith("AttributeConverter"))
            .and(classes()
                    .that()
                    .resideInAPackage(ROOT)
                    .and()
                    .areAssignableTo(Repository.class)
                    .should()
                    .haveSimpleNameEndingWith("JpaRepository"))
            .because("the suffix says what a class is: AnalysisEntity is the table, Analysis the domain");

    @ArchTest
    static final ArchRule enums_are_not_stored_as_text = classes()
            .that(DescribedPredicate.describe(
                    "entities and embeddables",
                    javaClass ->
                            javaClass.isAnnotatedWith(Entity.class) || javaClass.isAnnotatedWith(Embeddable.class)))
            .should(mapEnumsToPostgresEnumTypes())
            .because("an enum column is a PostgreSQL enum type and a set of enums an array of it, never text");

    @ArchTest
    static final ArchRule audited_entities_have_the_auditing_listener = classes()
            .that(DescribedPredicate.describe(
                    "have an auditing field",
                    javaClass -> javaClass.getFields().stream()
                            .anyMatch(field -> AUDITING_ANNOTATIONS.stream().anyMatch(field::isAnnotatedWith))))
            .should(haveTheAuditingListener())
            .because("without the listener the auditing annotations are silently ignored, and a NOT NULL column"
                    + " fails only on insert");

    @ArchTest
    static final ArchRule entities_have_a_version = classes()
            .that()
            .areAnnotatedWith(Entity.class)
            .should(haveAVersionField())
            .because("a write from a stale copy must fail instead of overwriting a newer row: every table that"
                    + " is updated in place has a VERSION column");

    @ArchTest
    static final ArchRule entities_hold_only_state = classes()
            .that()
            .resideInAPackage(DOMAIN_ADAPTER_ENTITY)
            .should(holdOnlyState())
            .because("a choice made in an entity is persistence code deciding on its own: the core builds the"
                    + " record and the adapter stores it (docs/coding-convention/backend-java-persistence.md"
                    + " \"No behaviour in the persistence layer\")");

    @ArchTest
    static final ArchRule persistence_adapters_write_entities_only_through_mappers = classes()
            .that()
            .resideInAPackage(DOMAIN_ADAPTER_PERSISTENCE)
            .should(setNoEntityFieldExceptAuditFields())
            .because("which fields a write covers and which value a field gets is the core's decision: a mapper"
                    + " copies the whole record onto the entity (docs/coding-convention/backend-java-persistence.md"
                    + " \"No behaviour in the persistence layer\")");

    @ArchTest
    static final ArchRule production_code_uses_only_the_time_types_of_the_convention = noClasses()
            .that()
            .resideInAPackage(ROOT)
            .should()
            .dependOnClassesThat(DescribedPredicate.describe(
                    "a time type the convention rules out",
                    javaClass -> RULED_OUT_TIME_TYPES.stream().anyMatch(javaClass::isAssignableTo)
                            || javaClass.isEquivalentTo(TimeZone.class)))
            .because("a moment is an Instant, a date a LocalDate, a time of day a LocalTime and a duration a"
                    + " Duration (docs/coding-convention/backend-java-persistence.md \"Time values\")");

    @ArchTest
    static final ArchRule entity_fields_use_the_types_of_the_convention = classes()
            .that(JPA_FIELD_HOLDERS)
            .should(useOnlyTheTypesOfTheConvention())
            .because("a field has the Java type that the table \"Mapping domain types\" of"
                    + " docs/coding-convention/backend-java-persistence.md gives for its kind of value");

    @ArchTest
    static final ArchRule durations_map_to_interval = classes()
            .that(JPA_FIELD_HOLDERS)
            .should(mapDurationsToInterval())
            .because("without @JdbcTypeCode(INTERVAL_SECOND) Hibernate maps a Duration to NUMERIC nanoseconds"
                    + " (docs/coding-convention/backend-java-persistence.md \"Time values\")");

    @ArchTest
    static final ArchRule libraries_depend_only_on_libraries = noClasses()
            .that()
            .resideInAPackage(LIBRARY)
            .should()
            .dependOnClassesThat(resideInAPackage(ROOT).and(not(resideInAPackage(LIBRARY))))
            .because("a shared library holds technical code only: it cannot even name a domain, BFF or"
                    + " orchestration type");

    private static GivenClassesConjunction topLevelClasses() {
        return classes().that().areTopLevelClasses().and().doNotHaveSimpleName("package-info");
    }

    private static ArchCondition<JavaClass> holdOnlyState() {
        return new ArchCondition<>("declare only accessors, overrides and JPA callbacks") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                for (JavaMethod method : javaClass.getMethods()) {
                    if (method.getModifiers().contains(JavaModifier.BRIDGE)
                            || isOverride(javaClass, method)
                            || isLifecycleCallback(method)
                            || isAccessor(javaClass, method)) {
                        continue;
                    }
                    events.add(SimpleConditionEvent.violated(
                            method, method.getFullName() + " is neither an accessor, an override nor a JPA callback"));
                }
                for (JavaConstructor constructor : javaClass.getConstructors()) {
                    boolean onlyConstructsAndSets = constructor.getCallsFromSelf().stream()
                                    .allMatch(
                                            call -> call.getTarget().getName().equals(JavaConstructor.CONSTRUCTOR_NAME))
                            && constructor.getFieldAccesses().stream()
                                    .allMatch(access -> access.getAccessType() == JavaFieldAccess.AccessType.SET);
                    if (!onlyConstructsAndSets) {
                        events.add(SimpleConditionEvent.violated(
                                constructor, constructor.getFullName() + " does more than set fields"));
                    }
                }
            }
        };
    }

    private static boolean isOverride(JavaClass javaClass, JavaMethod method) {
        return Stream.concat(javaClass.getAllRawSuperclasses().stream(), javaClass.getAllRawInterfaces().stream())
                .flatMap(supertype -> supertype.getMethods().stream())
                .filter(inherited -> !inherited.getModifiers().contains(JavaModifier.STATIC)
                        && !inherited.getModifiers().contains(JavaModifier.PRIVATE))
                .anyMatch(inherited -> inherited.getName().equals(method.getName())
                        && inherited.getRawParameterTypes().size()
                                == method.getRawParameterTypes().size());
    }

    private static boolean isLifecycleCallback(JavaMethod method) {
        return LIFECYCLE_CALLBACKS.stream().anyMatch(method::isAnnotatedWith);
    }

    private static boolean isAccessor(JavaClass javaClass, JavaMethod method) {
        String name = method.getName();
        String prefix = Stream.of("get", "set", "is")
                .filter(name::startsWith)
                .findFirst()
                .orElse("");
        if (prefix.isEmpty() || name.length() == prefix.length()) {
            return false;
        }
        String fieldName = fieldNameOfAccessor(name);
        int parameters = prefix.equals("set") ? 1 : 0;
        return javaClass.tryGetField(fieldName).isPresent()
                && method.getRawParameterTypes().size() == parameters
                && method.getCallsFromSelf().isEmpty()
                && method.getFieldAccesses().stream()
                        .allMatch(access -> access.getTarget().getName().equals(fieldName));
    }

    private static String fieldNameOfAccessor(String accessorName) {
        String property = accessorName.substring(accessorName.startsWith("is") ? 2 : 3);
        return Character.toLowerCase(property.charAt(0)) + property.substring(1);
    }

    private static ArchCondition<JavaClass> setNoEntityFieldExceptAuditFields() {
        return new ArchCondition<>("set no entity field except the audit fields") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                for (JavaMethodCall call : javaClass.getMethodCallsFromSelf()) {
                    if (!resideInAPackage(DOMAIN_ADAPTER_ENTITY).test(call.getTargetOwner())
                            || !call.getName().startsWith("set")
                            || call.getName().length() == "set".length()) {
                        continue;
                    }
                    boolean auditField = call.getTargetOwner()
                            .tryGetField(fieldNameOfAccessor(call.getName()))
                            .map(field -> AUDITING_ANNOTATIONS.stream().anyMatch(field::isAnnotatedWith))
                            .orElse(false);
                    if (!auditField) {
                        events.add(SimpleConditionEvent.violated(call, call.getDescription()));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> notUseNativeQueries() {
        return new ArchCondition<>("not use native queries") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                for (JavaMethod method : javaClass.getMethods()) {
                    boolean nativeQuery = method.isAnnotatedWith(NativeQuery.class)
                            || method.tryGetAnnotationOfType(Query.class)
                                    .map(Query::nativeQuery)
                                    .orElse(false);
                    if (nativeQuery) {
                        events.add(SimpleConditionEvent.violated(method, method.getFullName() + " is a native query"));
                    }
                }
                javaClass.getMethodCallsFromSelf().stream()
                        .filter(call -> NATIVE_QUERY_METHODS.contains(call.getName()))
                        .filter(call -> call.getTargetOwner().getPackageName().startsWith("jakarta.persistence")
                                || call.getTargetOwner().getPackageName().startsWith("org.hibernate"))
                        .forEach(call -> events.add(SimpleConditionEvent.violated(call, call.getDescription())));
            }
        };
    }

    private static ArchCondition<JavaClass> mapEnumsToPostgresEnumTypes() {
        return new ArchCondition<>("map every enum field to a PostgreSQL enum type or an array of one") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                for (JavaField field : javaClass.getFields()) {
                    if (!holdsEnums(field.getType())) {
                        continue;
                    }
                    int jdbcType = field.tryGetAnnotationOfType(JdbcTypeCode.class)
                            .map(JdbcTypeCode::value)
                            .orElse(Integer.MIN_VALUE);
                    if (jdbcType != SqlTypes.NAMED_ENUM && jdbcType != SqlTypes.ARRAY) {
                        events.add(SimpleConditionEvent.violated(
                                field,
                                field.getFullName() + " holds an enum without @JdbcTypeCode(NAMED_ENUM) or"
                                        + " @JdbcTypeCode(ARRAY)"));
                    } else if (jdbcType == SqlTypes.ARRAY
                            && field.tryGetAnnotationOfType(ColumnTransformer.class)
                                    .map(ColumnTransformer::write)
                                    .filter(write -> !write.isBlank())
                                    .isEmpty()) {
                        events.add(SimpleConditionEvent.violated(
                                field,
                                field.getFullName() + " is an enum array without a @ColumnTransformer(write ="
                                        + " \"cast(? as ...[])\"): Hibernate binds varchar[]"));
                    }
                }
            }
        };
    }

    private static boolean isPersistent(JavaField field) {
        return !field.getModifiers().contains(JavaModifier.STATIC) && !field.isAnnotatedWith(Transient.class);
    }

    private static ArchCondition<JavaClass> useOnlyTheTypesOfTheConvention() {
        return new ArchCondition<>("use only the field types of the persistence convention") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                for (JavaField field : javaClass.getFields()) {
                    if (!isPersistent(field)) {
                        continue;
                    }
                    JavaClass type = field.getRawType();
                    if (field.isAnnotatedWith(Lob.class)) {
                        events.add(SimpleConditionEvent.violated(
                                field, field.getFullName() + " is a @Lob: use byte[] on a BYTEA column"));
                    } else if (!allowedFieldType(field, type)) {
                        events.add(SimpleConditionEvent.violated(
                                field, field.getFullName() + " has the type " + type.getName()));
                    }
                }
            }
        };
    }

    private static boolean allowedFieldType(JavaField field, JavaClass type) {
        if (PLAIN_FIELD_TYPES.stream().anyMatch(type::isEquivalentTo)
                || type.isEnum()
                || type.isAnnotatedWith(Embeddable.class)
                || field.isAnnotatedWith(Convert.class)) {
            return true;
        }
        return (type.isEquivalentTo(List.class) || type.isEquivalentTo(Set.class))
                && (field.isAnnotatedWith(JdbcTypeCode.class) || field.isAnnotatedWith(ElementCollection.class));
    }

    private static ArchCondition<JavaClass> mapDurationsToInterval() {
        return new ArchCondition<>("map every Duration field with @JdbcTypeCode(INTERVAL_SECOND)") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                for (JavaField field : javaClass.getFields()) {
                    if (!isPersistent(field) || !field.getRawType().isEquivalentTo(Duration.class)) {
                        continue;
                    }
                    boolean interval = field.tryGetAnnotationOfType(JdbcTypeCode.class)
                            .map(code -> code.value() == SqlTypes.INTERVAL_SECOND)
                            .orElse(false);
                    if (!interval) {
                        events.add(SimpleConditionEvent.violated(
                                field, field.getFullName() + " is a Duration without @JdbcTypeCode(INTERVAL_SECOND)"));
                    }
                }
            }
        };
    }

    private static ArchCondition<JavaClass> haveTheAuditingListener() {
        return new ArchCondition<>("be annotated with @EntityListeners(AuditingEntityListener.class)") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                boolean listed = javaClass
                        .tryGetAnnotationOfType(EntityListeners.class)
                        .map(listeners -> Arrays.asList(listeners.value()).contains(AuditingEntityListener.class))
                        .orElse(false);
                if (!listed) {
                    events.add(SimpleConditionEvent.violated(
                            javaClass,
                            javaClass.getName() + " has an auditing field but no"
                                    + " @EntityListeners(AuditingEntityListener.class)"));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> haveAVersionField() {
        return new ArchCondition<>("have a field annotated with @Version") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                if (javaClass.getFields().stream().noneMatch(field -> field.isAnnotatedWith(Version.class))) {
                    events.add(SimpleConditionEvent.violated(
                            javaClass, javaClass.getName() + " has no field annotated with @Version"));
                }
            }
        };
    }

    private static boolean holdsEnums(JavaType type) {
        if (type.toErasure().isEnum()) {
            return true;
        }
        if (type instanceof JavaParameterizedType parameterized
                && parameterized.toErasure().isAssignableTo(Collection.class)) {
            return parameterized.getActualTypeArguments().stream()
                    .anyMatch(argument -> argument.toErasure().isEnum());
        }
        return type.toErasure().isArray() && type.toErasure().getComponentType().isEnum();
    }
}
