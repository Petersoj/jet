plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    // Define versions for `module-common.gradle.kts` plugins:
    implementation("io.freefair.lombok:io.freefair.lombok.gradle.plugin:9.8.3")
    implementation("net.ltgt.errorprone:net.ltgt.errorprone.gradle.plugin:5.2.0")
    implementation("io.github.ben-manes.versions:io.github.ben-manes.versions.gradle.plugin:0.67.0")

    // Define versions for `module-gradle-plugin.gradle.kts` plugins:
    implementation("io.github.gmazzo.gradle.testkit.jacoco:io.github.gmazzo.gradle.testkit.jacoco.gradle.plugin:1.1.2")
    implementation("com.gradle.plugin-publish:com.gradle.plugin-publish.gradle.plugin:2.2.1")
    implementation("org.gradle.plugin-compatibility:org.gradle.plugin-compatibility.gradle.plugin:1.1.0")

    // For constants used in `module-gradle-plugin.gradle.kts` plugins:
    implementation("org.jreleaser:org.jreleaser.gradle.plugin:1.27.0")
}
