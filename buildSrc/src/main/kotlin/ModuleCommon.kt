import org.gradle.api.Project

const val PROJECT_GROUP = "net.jacobpeterson.jet"
const val PROJECT_VERSION = "3.10.0"
const val PROJECT_GITHUB_URL = "https://github.com/Petersoj/jet"
const val JRELEASER_MAVEN_NAME = "jreleaser"
const val JRELEASER_MAVEN_REPOSITORY_DIRECTORY = "jreleaser-staging"

fun Project.packageName(): String = "$group.$name".replace("-", "")
