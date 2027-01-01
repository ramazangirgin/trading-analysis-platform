import net.ltgt.gradle.errorprone.CheckSeverity
import net.ltgt.gradle.errorprone.errorprone

plugins {
    `java-library`
    checkstyle
    id("com.diffplug.spotless")
    id("ca.cutterslade.analyze")
    id("net.ltgt.errorprone")
}

val libs = the<VersionCatalogsExtension>().named("libs")

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(libs.findVersion("java").get().requiredVersion))
    }
}

// Several subprojects share simple names ("core", "adapter", "api"). With a shared group they
// would get identical module coordinates, and Gradle would resolve them as one module.
group = "${project.group}" + project.path.replace(':', '.')

base {
    // Unique jar names: several subprojects share simple names such as "core" or "api".
    archivesName.set(project.path.removePrefix(":").replace(':', '-'))
}

dependencies {
    implementation(platform(libs.findLibrary("spring-boot-bom").get()))
    // One SLF4J version on the main and test classpaths (see the version in gradle/libs.versions.toml).
    implementation(platform(libs.findLibrary("slf4j-bom").get()))

    testImplementation(libs.findLibrary("spring-boot-starter-test").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())

    // The project's own Checkstyle checks (build-logic/checkstyle-rules, an included build), on the
    // classpath of checkstyleMain / checkstyleTest. Declaring any dependency replaces the plugin's
    // default one, so Checkstyle itself is declared too (same version as toolVersion below).
    add("checkstyle", libs.findLibrary("checkstyle").get())
    add("checkstyle", "tradinganalysisplatform:checkstyle-rules")
}

// Security pins (Dependabot), versions and removal conditions in gradle/libs.versions.toml. Applied to
// every source set, not to `implementation` alone: GitHub's dependency submission records every
// configuration, test fixtures included, and those do not extend `implementation`.
sourceSets.configureEach {
    val bucket = implementationConfigurationName
    dependencies {
        // Jackson 2 (docker-java-core, swagger-core-jakarta): the BOM aligns every Jackson 2 module.
        add(bucket, platform(libs.findLibrary("jackson2-bom").get()))
        // Jackson 3 (Spring Boot's BOM): the version in gradle/libs.versions.toml, above Spring Boot's.
        add(bucket, platform(libs.findLibrary("jackson3-bom").get()))

        constraints {
            // Bouncy Castle 1.82 from docker-java-core.
            for (alias in listOf("bouncycastle-bcprov", "bouncycastle-bcpkix", "bouncycastle-bcutil")) {
                add(bucket, libs.findLibrary(alias).get()) {
                    because("Dependabot alerts on Bouncy Castle (bcprov, bcpkix, bcutil)")
                }
            }
            // Tomcat 11.0.24 from Spring Boot's BOM.
            for (alias in listOf("tomcat-embed-core", "tomcat-embed-el", "tomcat-embed-websocket")) {
                add(bucket, libs.findLibrary(alias).get()) {
                    because("Dependabot alerts on Tomcat (tomcat-embed-core, -el, -websocket)")
                }
            }
        }
    }
}

// Guava 33.4.8-jre / 33.7.1-jre comes from Checkstyle and the plugins' helper configurations (apiHelper*,
// permit*, checkstyle), which do not extend `implementation`; the version is in gradle/libs.versions.toml.
configurations.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "com.google.guava" && requested.name == "guava") {
            useVersion(libs.findVersion("guava").get().requiredVersion)
            because("Dependabot alert on Guava (GHSA-xxph-c9ww-hj94)")
        }
    }
}

// Dependency analysis (gradle-dependency-analyze): the build fails on a library the code uses but the
// module does not declare, and on one it declares but does not use. Part of `check`. The plugin
// fails by default; exceptions go into its permit* configurations, in the build file of the module.
// See docs/coding-convention/repository-dependency-hygiene.md.
tasks.withType<ca.cutterslade.gradle.analyze.AnalyzeDependenciesTask>().configureEach {
    warnUsedUndeclared = false
    warnUnusedDeclared = false
    warnSuperfluous = false
    logDependencyInformationToFiles = true
}

// The plugin makes its tasks depend on every task of the module that produces classes or a jar: the
// tests, Checkstyle and (in :backend) bootTestRun, which fails without a database. The analysis needs
// the compiled classes only; the classpath inputs bring the other modules' jars on their own.
afterEvaluate {
    tasks.named("analyzeClassesDependencies") {
        setDependsOn(listOf("compileJava", "classes"))
    }
    tasks.named("analyzeTestClassesDependencies") {
        setDependsOn(listOf("compileJava", "classes", "compileTestJava", "testClasses"))
    }
    // A module without tests declares the test starter (every module gets it) but cannot use it.
    // Not permitted for modules with tests: there the permit would hide the starter from the aggregator.
    if (sourceSets["test"].allSource.isEmpty) {
        dependencies.add("permitTestUnusedDeclared", libs.findLibrary("spring-boot-starter-test").get())
    }
}

dependencies {
    // The test starter is the one aggregator: tests use AssertJ, JUnit, Mockito and Spring Test
    // through it, and a module without tests does not fail on it.
    add("permitTestAggregatorUse", libs.findLibrary("spring-boot-starter-test").get())
}

// The plugin copies the `api` declarations into its own apiHelper configurations, and has its own permit*
// ones; none of them sees the BOM imported on `implementation`, so a starter would resolve without a version.
configurations.matching { it.name.startsWith("apiHelper") || it.name.startsWith("permit") }.configureEach {
    dependencies.add(project.dependencies.platform(libs.findLibrary("spring-boot-bom").get().get()))
}

// Spring resolves @PathVariable/@RequestParam names from parameter names. The Spring Boot
// plugin sets this only on the application project, not on the modules.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-parameters")
}

// Error Prone and NullAway in every compilation (main, test, test fixtures). Everything under
// tr.girgin.backend is non-null unless marked @Nullable (org.jspecify.annotations.Nullable), so no
// package-info.java is needed. See docs/coding-convention/repository-null-safety.md.
// Modules whose NullAway findings are not fixed yet: one set of module paths for main code, one for
// tests and test fixtures. Each leaves its set once converted; the sets are deleted when empty.
val nullAwayExemptMain = setOf(
    ":backend:library:mapper",
    ":backend:domain:analysis:core",
    ":backend:domain:identity:core",
    ":backend:domain:settings:core",
    ":backend:domain:report:core",
    ":backend:domain:catalog:core",
    ":backend:bff:api",
    ":backend:bff:impl",
    ":backend:orchestration",
    ":backend:domain:analysis:adapter",
    ":backend:domain:identity:adapter",
    ":backend:domain:settings:adapter",
    ":backend:domain:report:adapter",
    ":backend:domain:catalog:adapter",
)
val nullAwayExemptTests = setOf(
    ":backend",
    ":backend:bff:api",
    ":backend:bff:impl",
    ":backend:orchestration",
    ":backend:library:mapper",
    ":backend:library:persistence",
    ":backend:domain:analysis:core",
    ":backend:domain:analysis:adapter",
    ":backend:domain:identity:core",
    ":backend:domain:identity:adapter",
    ":backend:domain:settings:core",
    ":backend:domain:settings:adapter",
    ":backend:domain:report:core",
    ":backend:domain:report:adapter",
    ":backend:domain:catalog:core",
    ":backend:domain:catalog:adapter",
)

dependencies {
    // A platform on each source set too: test fixtures do not see the module's `implementation`.
    sourceSets.configureEach {
        add(implementationConfigurationName, platform(libs.findLibrary("spring-boot-bom").get()))
        add(implementationConfigurationName, libs.findLibrary("jspecify").get())
    }
    add("permitUnusedDeclared", libs.findLibrary("jspecify").get())
    add("permitTestUnusedDeclared", libs.findLibrary("jspecify").get())
}

configurations.configureEach {
    if (name == "errorprone" || name.endsWith("Errorprone")) {
        dependencies.add(project.dependencies.create(libs.findLibrary("errorprone-core").get().get()))
        dependencies.add(project.dependencies.create(libs.findLibrary("nullaway").get().get()))
    }
}

tasks.withType<JavaCompile>().configureEach {
    val isMain = name == "compileJava"
    val exempt = if (isMain) nullAwayExemptMain else nullAwayExemptTests
    options.errorprone {
        disableAllWarnings.set(true)
        excludedPaths.set(".*/build/generated/.*")
        check("NullAway", if (project.path in exempt) CheckSeverity.OFF else CheckSeverity.ERROR)
        option("NullAway:AnnotatedPackages", "tr.girgin.backend")
        option("NullAway:JSpecifyMode", "true")
        if (!isMain) {
            option("NullAway:HandleTestAssertionLibraries", "true")
        }
    }
}

// Testcontainers on a Podman machine (macOS, Windows): Ryuk, its cleanup container, mounts the
// DOCKER_HOST socket path, which is the host's path and does not exist inside the machine's VM
// ("read-only file system"). A rootful machine serves the API at /run/podman/podman.sock inside the
// VM, so Ryuk gets that path and keeps cleaning up; a rootless machine's path depends on its user,
// so Ryuk is switched off there. Docker, and Podman on Linux without a machine, need neither. A
// value set in the environment always wins.
val podmanMachineTestcontainersEnv: Map<String, String> by lazy {
    val dockerHost = providers.environmentVariable("DOCKER_HOST").orNull.orEmpty()
    val onPodmanMachine = dockerHost.contains("/podman/machine/") || dockerHost.contains("podman-machine")
    val alreadySet = listOf("TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE", "TESTCONTAINERS_RYUK_DISABLED")
        .any { providers.environmentVariable(it).isPresent }
    if (!onPodmanMachine || alreadySet) {
        emptyMap()
    } else {
        val rootful = providers.exec {
            commandLine("podman", "machine", "inspect", "--format", "{{.Rootful}}")
            isIgnoreExitValue = true
        }.standardOutput.asText.get().trim() == "true"
        if (rootful) {
            mapOf("TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE" to "/run/podman/podman.sock")
        } else {
            mapOf("TESTCONTAINERS_RYUK_DISABLED" to "true")
        }
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    environment(podmanMachineTestcontainersEnv)
}

// Checkstyle on main and test sources (checkstyleMain, checkstyleTest), part of `check` and so of
// `build`. One config for every module: config/checkstyle/checkstyle.xml.
// See docs/coding-convention/backend-java-checkstyle.md.
checkstyle {
    toolVersion = libs.findVersion("checkstyle").get().requiredVersion
    configDirectory.set(rootProject.layout.projectDirectory.dir("config/checkstyle"))
    maxWarnings = 0
    isIgnoreFailures = false
}

sourceSets.configureEach {
    val sourceSet = this
    tasks.named<Checkstyle>(getTaskName("checkstyle", null)) {
        // .properties files too (UniqueProperties); Gradle passes only the Java sources by default.
        source(sourceSet.resources.matching { include("**/*.properties") })
        // Generated sources (MapStruct *Impl) are not ours to style.
        exclude { it.file.invariantSeparatorsPath.contains("/build/generated/") }
        // MagicNumber covers main sources only: tests spell out expected values.
        if (sourceSet.name != SourceSet.MAIN_SOURCE_SET_NAME) {
            configProperties = mapOf("magicNumberSeverity" to "ignore")
        }
    }
}

// Formatting: Spotless with Palantir Java Format. spotlessCheck is part of `check` and so of
// `build`; spotlessApply (or `mise run format`) fixes what it reports.
// -PspotlessRatchetFrom=<ref> limits both to files changed since that Git ref (the pre-commit hook
// passes HEAD). See docs/coding-convention/backend-java-formatting.md.
spotless {
    providers.gradleProperty("spotlessRatchetFrom").orNull?.let { ratchetFrom(it) }
    java {
        // Hand-written sources only: generated ones (MapStruct *Impl) live under build/.
        target("src/*/java/**/*.java")
        palantirJavaFormat(libs.findVersion("palantirJavaFormat").get().requiredVersion)
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
}
