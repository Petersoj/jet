plugins {
    id("module-common")
}

description = "A simple, lightweight, modern, turnkey, Java web client library."

dependencies {
    api(project(":module:common"))

    implementation(libs.jetty.client)
    implementation(libs.jetty.client.http2)
}
