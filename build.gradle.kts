import org.jreleaser.model.Active.ALWAYS
import org.jreleaser.model.Active.NEVER

plugins {
    java
    `jacoco-report-aggregation`
    id(libs.plugins.jreleaser.get().pluginId)
    alias(libs.plugins.versionCatalogUpdate)
}

group = PROJECT_GROUP
version = PROJECT_VERSION

repositories {
    mavenCentral()
}

dependencies {
    jacocoAggregation(project(":module:common"))
    jacocoAggregation(project(":module:client"))
    jacocoAggregation(project(":module:server"))
    jacocoAggregation(project(":module:openapi-annotations"))
    jacocoAggregation(project(":module:openapi-annotations-plugin"))
}

tasks.withType(Test::class).configureEach {
    finalizedBy(tasks.testCodeCoverageReport)
}

jreleaser {
    signing {
        pgp {
            active = ALWAYS
            armored = true
        }
    }
    deploy {
        maven {
            mavenCentral {
                create("sonatype") {
                    active = ALWAYS
                    url = "https://central.sonatype.com/api/v1/publisher"
                    stagingRepositories.add(layout.buildDirectory.dir(JRELEASER_MAVEN_REPOSITORY_DIRECTORY)
                            .map { it.asFile.path })
                    skipPublicationCheck = true
                }
            }
        }
    }
    release {
        github {
            uploadAssets = NEVER
        }
    }
}

tasks.jreleaserFullRelease {
    dependsOn(subprojects.map { it.tasks.matching { task -> task.name in setOf("build", "publish") } })
    dependsOn(tasks.build)
}
