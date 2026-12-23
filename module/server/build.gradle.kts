plugins {
    id("module-common")
}

description = "A simple, lightweight, modern, turnkey, Java web server library."

dependencies {
    api(project(":module:common"))

    api(libs.caffeine)

    implementation(libs.jetty.server)
    implementation(libs.jetty.server.alpn)
    implementation(libs.jetty.server.http2)
    implementation(libs.jetty.server.websocket)
}

tasks.withType(Javadoc::class).configureEach {
    options {
        (this as StandardJavadocDocletOptions).links(
                "https://javadoc.io/doc/com.github.ben-manes.caffeine/caffeine/${libs.caffeine.get().version}")
    }
}
