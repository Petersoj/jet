enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS") // TODO remove once no longer experimental
rootProject.name = "jet"
include("module:common")
include("module:client")
include("module:server")
include("module:openapi-annotations")
include("module:openapi-annotations-plugin")
