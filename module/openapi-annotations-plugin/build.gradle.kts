import org.gradle.plugin.compatibility.compatibility
import org.jreleaser.model.api.signing.Signing.GPG_PASSPHRASE
import org.jreleaser.model.api.signing.Signing.GPG_SECRET_KEY
import org.jreleaser.util.Env.JRELEASER_ENV_PREFIX
import java.lang.System.getenv

plugins {
    `module-common`
    alias(libs.plugins.gradlePlugin.testKitJacoco)
    signing
    alias(libs.plugins.gradlePlugin.publish)
    alias(libs.plugins.gradlePlugin.compatibility)
}

description = "A code-first OpenAPI specification annotations processor Gradle plugin."

val jsonSchemaGeneratorVersion = "5.0.0"

dependencies {
    api(projects.module.openapiAnnotations)
    implementation(libs.gson)
    api(libs.jsonschema.generator)
    api(libs.jsonschema.jackson)
    implementation(libs.jsonschema.validator)
}

// Gradle Test Kit already provides an SLF4J binding
configurations.testRuntimeOnly {
    val logback = libs.logback.get()
    exclude(logback.group, logback.name)
}

tasks.withType(Javadoc::class).configureEach {
    options {
        (this as StandardJavadocDocletOptions).links(
                "https://javadoc.io/doc/com.github.victools/jsonschema-generator/" +
                        "${libs.jsonschema.generator.get().version}",
                "https://javadoc.io/doc/com.github.victools/jsonschema-module-jackson/" +
                        "${libs.jsonschema.jackson.get().version}")
    }
}

gradlePlugin {
    website = PROJECT_GITHUB_URL
    vcsUrl = website.map { "$it.git" }
    val implementationClassName = "JetOpenApiAnnotationsPlugin"
    plugins.create(implementationClassName) {
        val pluginPackage = project.packageName()
        id = pluginPackage
        implementationClass = "$pluginPackage.$implementationClassName"
        displayName = "Jet OpenAPI Annotations Plugin"
        description = project.description
        tags = listOf("jet", "openapi", "annotations")
        compatibility {
            features.configurationCache = true
        }
    }
}

signing {
    val secretKey = getenv(JRELEASER_ENV_PREFIX + GPG_SECRET_KEY)
    val passphrase = getenv(JRELEASER_ENV_PREFIX + GPG_PASSPHRASE)
    if (secretKey != null && passphrase != null) {
        useInMemoryPgpKeys(secretKey, passphrase)
    }
}

tasks.withType(Sign::class).configureEach {
    val predicate = provider {
        tasks.none { it is PublishToMavenLocal } && tasks.any { it is PublishToMavenRepository }
    }
    onlyIf { predicate.get() }
}

// The `com.gradle.plugin-publish` plugin creates `MavenRepository` publications that should not be published to
// `JRELEASER_MAVEN_NAME`, so use conditional publishing:
// https://docs.gradle.org/current/userguide/publishing_customization.html#sec:publishing_maven:conditional_publishing
tasks.withType(PublishToMavenRepository::class).configureEach {
    val predicate = provider {
        publication == publishing.publications[JRELEASER_MAVEN_NAME] &&
                repository == publishing.repositories[JRELEASER_MAVEN_NAME]
    }
    onlyIf { predicate.get() }
}

tasks.publishPlugins.configure { dependsOn(tasks.build) }
