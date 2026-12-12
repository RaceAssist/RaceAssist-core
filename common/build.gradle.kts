plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

version = project.version.toString()

// Code with no Bukkit or Paper dependency, so this module does not compile against paper-api
dependencies {
    implementation(libs.kotlinx.serialization.json)
    // BetList is an Exposed table
    api(libs.exposed.core)
    api(libs.exposed.java.time)
}
