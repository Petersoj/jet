import org.jreleaser.model.api.signing.Signing.GPG_PASSPHRASE
import org.jreleaser.model.api.signing.Signing.GPG_SECRET_KEY
import org.jreleaser.util.Env.JRELEASER_ENV_PREFIX
import java.lang.System.getenv

plugins {
    id("module-common")
    id("io.github.gmazzo.gradle.testkit.jacoco")
    signing
    id("com.gradle.plugin-publish")
    id("org.gradle.plugin-compatibility")
}

// Gradle Test Kit already provides an SLF4J binding
configurations.testRuntimeOnly {
    exclude("ch.qos.logback", "logback-classic")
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
    onlyIf {
        predicate.get()
    }
}

// The `com.gradle.plugin-publish` plugin creates `MavenRepository` publications that should not be published to
// `JRELEASER_MAVEN_NAME`, so use conditional publishing:
// https://docs.gradle.org/current/userguide/publishing_customization.html#sec:publishing_maven:conditional_publishing
tasks.withType(PublishToMavenRepository::class).configureEach {
    val predicate = provider {
        publication == publishing.publications[JRELEASER_MAVEN_NAME] &&
                repository == publishing.repositories[JRELEASER_MAVEN_NAME]
    }
    onlyIf {
        predicate.get()
    }
}

tasks.publishPlugins.configure {
    dependsOn(tasks.build)
}
