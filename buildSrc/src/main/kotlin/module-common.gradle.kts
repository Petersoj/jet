import net.ltgt.gradle.errorprone.CheckSeverity.WARN
import net.ltgt.gradle.errorprone.errorprone
import org.gradle.api.JavaVersion.VERSION_25
import org.gradle.api.tasks.testing.logging.TestLogEvent.FAILED
import org.gradle.api.tasks.testing.logging.TestLogEvent.PASSED
import org.gradle.api.tasks.testing.logging.TestLogEvent.SKIPPED

plugins {
    `java-library`
    id("io.freefair.lombok")
    id("net.ltgt.errorprone")
    jacoco
    `maven-publish`
}

val libs = extensions.getByType(VersionCatalogsExtension::class).named("libs")

group = PROJECT_GROUP
version = PROJECT_VERSION

java {
    sourceCompatibility = VERSION_25
    targetCompatibility = VERSION_25
    withJavadocJar()
    withSourcesJar()
}

repositories {
    mavenCentral()
}

dependencies {
    api(libs.findLibrary("jspecify").get())
    api(libs.findLibrary("guava").get())

    implementation(libs.findLibrary("slf4j").get())

    errorprone(libs.findLibrary("errorProne").get())
    errorprone(libs.findLibrary("nullaway").get())
    errorprone(libs.findLibrary("finalCoat").get())

    testImplementation(platform(libs.findLibrary("junit.bom").get()))
    testImplementation(libs.findLibrary("junit.jupiter").get())
    testRuntimeOnly(libs.findLibrary("junit.platform").get())

    testRuntimeOnly(libs.findLibrary("logback").get())
}

tasks.withType(JavaCompile::class).configureEach {
    options.errorprone {
        allErrorsAsWarnings = true
        allSuggestionsAsWarnings = true
        disableWarningsInGeneratedCode = true
        excludedPaths = ".*/build/.*"

        disable("MissingSummary")
        disable("NullableOptional")
        check("Varifier", WARN)
        check("IdentifierName", WARN)
        check("MissingBraces", WARN)
        check("FieldCanBeFinal", WARN)
        check("MissingDefault", WARN)
        check("SwitchDefault", WARN)
        check("RedundantNullCheck", WARN)
        check("FieldMissingNullable", WARN)
        check("ParameterMissingNullable", WARN)
        check("ReturnMissingNullable", WARN)

        check("NullAway", WARN)
        option("NullAway:OnlyNullMarked", true)
        option("NullAway:JSpecifyMode", true)
        check("RequireExplicitNullMarking", WARN)

        check("FinalCoat", WARN)
    }
}

tasks.withType(Test::class).configureEach {
    useJUnitPlatform()
    systemProperty("junit.jupiter.tempdir.cleanup.mode.default", "ON_SUCCESS")
    systemProperty("java.io.tmpdir", temporaryDir.path)
    testLogging {
        events(PASSED, SKIPPED, FAILED)
        showStandardStreams = true
    }
    finalizedBy(tasks.jacocoTestReport)
}

tasks.withType(JacocoReport::class).configureEach {
    dependsOn(tasks.test)
    reports.xml.required = true
}

tasks.withType(Javadoc::class).configureEach {
    options {
        (this as StandardJavadocDocletOptions).addBooleanOption("Xdoclint:none", true)
        links("https://docs.oracle.com/en/java/javase/${java.targetCompatibility.majorVersion}/docs/api/",
                "https://jspecify.dev/docs/api/",
                "https://guava.dev/releases/${libs.findLibrary("guava").get().get().version}/api/docs/",
                "https://errorprone.info/api/latest/")
    }
    project.configurations
            .flatMap { it.dependencies.withType(ProjectDependency::class) }
            .map { project(it.path) }
            .filter { it != this@configureEach.project }
            .forEach {
                it.tasks.withType(Javadoc::class).forEach { dependencyJavadocTask ->
                    this@configureEach.dependsOn(dependencyJavadocTask)
                    this@configureEach.options {
                        (this as StandardJavadocDocletOptions).linksOffline(
                                "https://javadoc.io/doc/${it.group}/${it.name}/${it.version}/",
                                dependencyJavadocTask.destinationDir!!.path)
                    }
                }
            }
}

publishing {
    publications.create(JRELEASER_MAVEN_NAME, MavenPublication::class) {
        from(components["java"])
        pom {
            name = provider { artifactId }
            description = provider { project.description }
            url = PROJECT_GITHUB_URL
            inceptionYear = "2025"
            licenses {
                license {
                    name = "MIT License"
                    url = "https://opensource.org/licenses/MIT"
                }
            }
            developers {
                developer {
                    id = "Petersoj"
                    name = "Jacob Peterson"
                }
            }
            scm {
                connection = pom.url.map { "scm:git:$it.git" }
                developerConnection = connection
                url = pom.url
            }
        }
    }
    repositories.maven {
        name = JRELEASER_MAVEN_NAME
        url = uri(rootProject.layout.buildDirectory.dir(JRELEASER_MAVEN_REPOSITORY_DIRECTORY))
    }
}
