plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

version = project.version.toString()

dependencies {
    compileOnly(libs.paper.api)
    // The config types and the shared Json instance expose kotlinx-serialization types
    api(libs.kotlinx.serialization.json)
}
