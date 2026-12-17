import xyz.jpenilla.resourcefactory.bukkit.Permission
import xyz.jpenilla.resourcefactory.paper.PaperPluginYaml

plugins {
    java
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.shadow)
    alias(libs.plugins.run.paper)
    alias(libs.plugins.resource.factory)
}

version = project.version.toString()

dependencies {
    implementation(project(":common"))
    implementation(project(":api"))
    compileOnly(libs.paper.api)

    compileOnly(libs.vault.api)
    // Optional HTTP API host. At runtime the classes come from the MineAuth plugin (joinClasspath), so it is not bundled.
    compileOnly(libs.mineauth.api)
    // paper-api no longer exposes json-simple, but the Paper server still ships it at runtime
    compileOnly(libs.json.simple) { isTransitive = false }

    implementation(libs.bundles.commands.paper)
    // cloud-kotlin-coroutines pulls an old kotlin-reflect (2.0.x) transitively; align it with the stdlib
    implementation(libs.kotlin.reflect)

    implementation(libs.inventoryframework)
    // JDBC drivers (MySQL / SQLite) are not bundled: Paper ships both on the server classpath,
    // and the plugin class loader asks the server first, so a bundled copy was never used.

    implementation(libs.bundles.ktor.client)

    implementation(libs.bundles.exposed)

    implementation(libs.bundles.coroutines.bukkit)

    implementation(libs.kotlinx.serialization.json)

    implementation(libs.kotlin.result)

    implementation(libs.koin.core)

    // compileOnly is not on the test class path; the translation test needs Adventure from paper-api
    testImplementation(libs.paper.api)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

val pluginGroup = "dev.nikomaru.raceassist"

// Dependencies bundled in the jar. Every other external runtimeClasspath dependency is downloaded by
// Paper at startup through RaceAssistLoader.
fun isBundled(
    group: String,
    version: String,
): Boolean =
    // this project's own modules
    group == pluginGroup ||
        // cloud is a snapshot that Paper's Maven Central mirror does not have; geantyref is relocated below
        group == "org.incendo" ||
        group == "io.leangen.geantyref" ||
        // relocated below, so they must be in the jar
        group == "io.insert-koin" ||
        group == "com.github.stefvanschie.inventoryframework" ||
        version.endsWith("-SNAPSHOT")

// runtimeClasspath dependencies that are not bundled (KMP libraries resolve to their -jvm artifacts)
val runtimeLibraries =
    configurations.runtimeClasspath.map { configuration ->
        configuration.incoming.artifacts.artifacts
            .mapNotNull { it.id.componentIdentifier as? ModuleComponentIdentifier }
            .filterNot { isBundled(it.group, it.version) }
            .map { "${it.group}:${it.module}:${it.version}" }
            .distinct()
    }

// Library list read by RaceAssistLoader
val generatePaperLibraries by tasks.registering {
    val libraries = runtimeLibraries
    val outputDirectory = layout.buildDirectory.dir("generated/paper-libraries")
    // regenerate only when the dependencies change
    inputs.property("libraries", libraries)
    outputs.dir(outputDirectory)
    doLast {
        outputDirectory.get().file("paper-libraries.txt").asFile.writeText(libraries.get().joinToString("\n"))
    }
}

sourceSets.main {
    resources.srcDir(generatePaperLibraries)
}

tasks {
    build {
        dependsOn("shadowJar")
    }
    shadowJar {
        // cloud is bundled but not relocated, like PluginTemplateKt and MineAuth: kotlin-reflect reads
        // class names from Kotlin metadata, which shadow does not rewrite, so a relocated cloud breaks
        // installCoroutineSupport (ClassNotFoundException: org.incendo.cloud.context.CommandContext).
        relocate("io.leangen.geantyref", "$pluginGroup.shaded.typetoken")
        relocate("com.github.stefvanschie.inventoryframework", "$pluginGroup.inventoryframework")
        // Other plugins on the same server (MineAuth, for one) also use Koin; keep GlobalContext private to RaceAssist
        relocate("org.koin", "$pluginGroup.libs.org.koin")
        // Paper downloads these at startup, so they are not bundled
        dependencies {
            exclude { !isBundled(it.moduleGroup, it.moduleVersion) }
        }
    }

    runServer {
        minecraftVersion("26.3")
        val plugins = runPaper.downloadPluginsSpec {
            //Vault
            url("https://github.com/MilkBowl/Vault/releases/download/1.7.3/Vault.jar")
        }
        downloadPlugins {
            downloadPlugins.from(plugins)
        }
    }
}
sourceSets.main {
    resourceFactory {
        paperPluginYaml {
            name = rootProject.name
            version = project.version.toString()
            website = "https://github.com/morinoparty/RaceAssist-core"
            main = "$group.RaceAssist"
            loader = "$group.RaceAssistLoader"
            apiVersion = "26.2"
            dependencies {
                // Optional economy provider. Load it first and join its class path so the Vault API classes resolve.
                server("Vault", load = PaperPluginYaml.Load.BEFORE, required = false, joinClasspath = true)
                // Optional HTTP API host. Load it first and join its class path so the mineauth-api classes resolve.
                server("MineAuth", load = PaperPluginYaml.Load.BEFORE, required = false, joinClasspath = true)
            }
            permissions {
                register("raceassist.admin") {
                    default = Permission.Default.OP
                    children(
                        "raceassist.commands.audience.join",
                        "raceassist.commands.audience.leave",
                        "raceassist.commands.audience.list",
                        "raceassist.commands.bet.can",
                        "raceassist.commands.bet.delete",
                        "raceassist.commands.bet.list",
                        "raceassist.commands.bet.open",
                        "raceassist.commands.bet.rate",
                        "raceassist.commands.bet.return.jockey",
                        "raceassist.commands.bet.revert.all",
                        "raceassist.commands.bet.revert.jockey",
                        "raceassist.commands.bet.revert.player",
                        "raceassist.commands.bet.revert.row",
                        "raceassist.commands.bet.unit",
                        "raceassist.commands.horse.detect",
                        "raceassist.commands.horse.ownerdelete",
                        "raceassist.commands.place.central",
                        "raceassist.commands.place.create",
                        "raceassist.commands.place.degree",
                        "raceassist.commands.place.finish",
                        "raceassist.commands.place.reverse",
                        "raceassist.commands.place.set",
                        "raceassist.commands.place.staff",
                        "raceassist.commands.player.add",
                        "raceassist.commands.player.delete",
                        "raceassist.commands.player.list",
                        "raceassist.commands.player.remove",
                        "raceassist.commands.player.replacement",
                        "raceassist.commands.race.debug",
                        "raceassist.commands.race.horse",
                        "raceassist.commands.race.start",
                        "raceassist.commands.race.stop",
                        "raceassist.commands.reload",
                        "raceassist.commands.setting.copy",
                        "raceassist.commands.setting.create",
                        "raceassist.commands.setting.delete",
                        "raceassist.commands.setting.lap",
                        "raceassist.commands.setting.placeId",
                        "raceassist.commands.setting.replacement",
                        "raceassist.commands.setting.staff",
                        "raceassist.commands.setting.view",
                    )
                }
                register("raceassist.user") {
                    default = Permission.Default.TRUE
                    children(
                        "raceassist.commands.audience.join",
                        "raceassist.commands.audience.leave",
                        "raceassist.commands.bet.open",
                        // /ra horse detect had no node up to 2.0.0, so every player keeps it unless an admin revokes it
                        "raceassist.commands.horse.detect",
                        "raceassist.commands.horse.ownerdelete",
                    )
                }
                // The HTTP API checks these nodes for players who are often offline. MineAuth evaluates an offline
                // player through LuckPerms and, when LuckPerms has no value, falls back to the node's own registered
                // default; an unregistered node would default to OP and refuse every player.
                register("raceassist.commands.bet.open") {
                    default = Permission.Default.TRUE
                }
                register("raceassist.commands.bet.list") {
                    default = Permission.Default.OP
                }
            }
        }
    }
}
