plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    // Define versions for `module-common.gradle.kts` plugins:
    implementation(libsPlugin(libs.plugins.lombok))
    implementation(libsPlugin(libs.plugins.errorProne))

    // Define versions for `module-gradle-plugin.gradle.kts` plugins:
    implementation(libsPlugin(libs.plugins.gradleTestKitJacoco))
    implementation(libsPlugin(libs.plugins.gradlePluginPublish))
    implementation(libsPlugin(libs.plugins.gradlePluginCompatibility))

    // For constants used in `module-gradle-plugin.gradle.kts`:
    implementation(libsPlugin(libs.plugins.jreleaser))
}

fun libsPlugin(plugin: Provider<PluginDependency>) =
        plugin.map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" }
