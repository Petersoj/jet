plugins {
    id("module-common")
}

description = "The common module for various Jet modules."

dependencies {
    implementation(libs.jetty.http)

    val brotli4j = libs.brotli4j.get()
    setOf("brotli4j",
            "native-linux-x86_64", "native-linux-aarch64",
            "native-osx-x86_64", "native-osx-aarch64",
            "native-windows-x86_64", "native-windows-aarch64")
            .forEach { implementation("${brotli4j.group}:${it}:${brotli4j.version}") }

    val zstdJni = libs.zstdJni.get()
    setOf("linux_amd64", "linux_aarch64",
            "darwin_x86_64", "darwin_aarch64",
            "win_amd64", "win_aarch64")
            .forEach { implementation("${zstdJni.group}:${zstdJni.name}:${zstdJni.version}:${it}") }
}
