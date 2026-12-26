plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    implementation(libsPlugin(libs.plugins.lombok))
    implementation(libsPlugin(libs.plugins.errorProne))
    implementation(libsPlugin(libs.plugins.gradlePlugin.testKitJacoco))
    implementation(libsPlugin(libs.plugins.gradlePlugin.publish))
    implementation(libsPlugin(libs.plugins.gradlePlugin.compatibility))
    implementation(libsPlugin(libs.plugins.jreleaser))
}

fun libsPlugin(plugin: Provider<PluginDependency>) =
        plugin.map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" }
