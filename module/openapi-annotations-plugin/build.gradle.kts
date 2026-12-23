import org.gradle.plugin.compatibility.compatibility

plugins {
    id("module-gradle-plugin")
}

description = "A code-first OpenAPI specification annotations processor Gradle plugin."

val jsonSchemaGeneratorVersion = "5.0.0"

dependencies {
    api(project(":module:openapi-annotations"))

    implementation(libs.gson)

    api(libs.jsonschema.generator)
    api(libs.jsonschema.jackson)

    implementation(libs.jsonschema.validator)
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
        val pluginPackage = "$PROJECT_GROUP.openapiannotationsplugin"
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
