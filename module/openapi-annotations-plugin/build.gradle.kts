import org.gradle.plugin.compatibility.compatibility

plugins {
    id("module-gradle-plugin")
}

description = "A code-first OpenAPI specification annotations processor Gradle plugin."

val jsonSchemaGeneratorVersion = "5.0.0"

dependencies {
    api(project(":module:openapi-annotations"))

    implementation("com.google.code.gson:gson:2.15.0")

    api("com.github.victools:jsonschema-generator:$jsonSchemaGeneratorVersion")
    api("com.github.victools:jsonschema-module-jackson:$jsonSchemaGeneratorVersion")

    implementation("com.networknt:json-schema-validator:3.0.9")
}

tasks.withType(Javadoc::class).configureEach {
    options {
        (this as StandardJavadocDocletOptions).links(
                "https://javadoc.io/doc/com.github.victools/jsonschema-generator/$jsonSchemaGeneratorVersion",
                "https://javadoc.io/doc/com.github.victools/jsonschema-module-jackson/$jsonSchemaGeneratorVersion")
    }
}

gradlePlugin {
    website = PROJECT_GITHUB_URL
    vcsUrl = website.map { "$it.git" }
    plugins.create("JetOpenApiAnnotationsPlugin") {
        val pluginPackage = "$PROJECT_GROUP.openapiannotationsplugin"
        id = pluginPackage
        implementationClass = "$pluginPackage.JetOpenApiAnnotationsPlugin"
        displayName = "Jet OpenAPI Annotations Plugin"
        description = project.description
        tags = listOf("jet", "openapi", "annotations")
        compatibility {
            features.configurationCache = true
        }
    }
}
