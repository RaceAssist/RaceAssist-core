/*
 * Copyright © 2021-2024 Nikomaru <nikomaru@nikomaru.dev>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package dev.nikomaru.raceassist

import com.github.shynixn.mccoroutine.bukkit.SuspendingJavaPlugin
import com.github.shynixn.mccoroutine.bukkit.registerSuspendingEvents
import dev.nikomaru.raceassist.api.VaultAPI
import dev.nikomaru.raceassist.api.core.PlaceType
import dev.nikomaru.raceassist.api.core.RaceAssistAPI
import dev.nikomaru.raceassist.api.core.manager.*
import dev.nikomaru.raceassist.commands.HelpCommand
import dev.nikomaru.raceassist.commands.ReloadCommand
import dev.nikomaru.raceassist.commands.audience.AudienceJoinCommand
import dev.nikomaru.raceassist.commands.audience.AudienceLeaveCommand
import dev.nikomaru.raceassist.commands.audience.AudienceListCommand
import dev.nikomaru.raceassist.games.bet.commands.*
import dev.nikomaru.raceassist.data.database.BetList
import dev.nikomaru.raceassist.data.files.RaceUtils
import dev.nikomaru.raceassist.utils.files.Config
import dev.nikomaru.raceassist.commands.horse.HorseDetectCommand
import dev.nikomaru.raceassist.commands.horse.OwnerDeleteCommand
import dev.nikomaru.raceassist.commands.place.PlaceCentralCommand
import dev.nikomaru.raceassist.commands.place.PlaceCreateCommand
import dev.nikomaru.raceassist.commands.place.PlaceDegreeCommand
import dev.nikomaru.raceassist.commands.place.PlaceFinishCommand
import dev.nikomaru.raceassist.commands.place.PlaceReverseCommand
import dev.nikomaru.raceassist.commands.place.PlaceSetCommand
import dev.nikomaru.raceassist.commands.place.PlaceStaffCommand
import dev.nikomaru.raceassist.commands.player.PlayerAddCommand
import dev.nikomaru.raceassist.commands.player.PlayerDeleteCommand
import dev.nikomaru.raceassist.commands.player.PlayerListCommand
import dev.nikomaru.raceassist.commands.player.PlayerRemoveCommand
import dev.nikomaru.raceassist.commands.player.PlayerReplacementCommand
import dev.nikomaru.raceassist.commands.race.RaceDebugCommand
import dev.nikomaru.raceassist.commands.race.RaceHorseCommand
import dev.nikomaru.raceassist.commands.race.RaceStartCommand
import dev.nikomaru.raceassist.commands.race.RaceStopCommand
import dev.nikomaru.raceassist.games.horse.events.HorseBreedEvent
import dev.nikomaru.raceassist.games.horse.events.HorseKillEvent
import dev.nikomaru.raceassist.games.horse.events.HorseTamedEvent

import dev.nikomaru.raceassist.commands.race.*
import dev.nikomaru.raceassist.commands.setting.*
import dev.nikomaru.raceassist.event.place.SetCentralPointEvent
import dev.nikomaru.raceassist.event.place.SetInsideCircuitEvent
import dev.nikomaru.raceassist.event.place.SetOutsideCircuitEvent
import dev.nikomaru.raceassist.utils.translation.TranslateManagerImpl
import dev.nikomaru.raceassist.commands.parser.IdParser
import dev.nikomaru.raceassist.commands.utils.CommandSuggestions
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.utils.Utils
import dev.nikomaru.raceassist.utils.Utils.client
import dev.nikomaru.raceassist.web.RaceAssistMineAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bukkit.Server
import org.bukkit.command.CommandSender
import org.incendo.cloud.annotations.AnnotationParser
import org.incendo.cloud.bukkit.BukkitCommandMeta
import org.incendo.cloud.bukkit.CloudBukkitCapabilities
import org.incendo.cloud.description.Description
import org.incendo.cloud.execution.ExecutionCoordinator
import org.incendo.cloud.kotlin.coroutines.annotations.installCoroutineSupport
import org.incendo.cloud.minecraft.extras.RichDescription
import org.incendo.cloud.paper.LegacyPaperCommandManager
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.context.GlobalContext
import org.koin.dsl.module
import java.io.File
import java.io.InputStreamReader
import java.util.*

open class RaceAssist : SuspendingJavaPlugin(), RaceAssistAPI, KoinComponent {

    val plugin: RaceAssist by inject()
    private val injectServer: Server by inject()
    private val translateManager: TranslateManager by inject()

    // Typed as AutoCloseable so this class never refers to a MineAuth type (MineAuth is optional)
    private var httpApiRegistration: AutoCloseable? = null

    override suspend fun onEnableAsync() {
        // Plugin startup logic
        api = this
        setupKoin()
        Config.load()
        settingDatabase()
        setCommand()
        VaultAPI.setupEconomy()
        translateManager.load()
        loadResources()
        registerEvents()
        registerHttpApi()
    }


    override suspend fun onDisableAsync() {
        // Plugin shutdown logic
        httpApiRegistration?.close()
        httpApiRegistration = null
        // Koin is not started when enabling failed early
        GlobalContext.getOrNull()?.getOrNull<TranslateManager>()?.unload()
        client.close()
    }

    private fun setupKoin() {
        val appModule = module {
            single<RaceAssist> { this@RaceAssist }
            single<Server> { server }
            single<TranslateManager> { TranslateManagerImpl(File(this@RaceAssist.dataFolder, "translation"), this@RaceAssist.logger) }
        }

        GlobalContext.getOrNull() ?: GlobalContext.startKoin {
            modules(appModule)
        }
    }

    private suspend fun loadResources() {
        withContext(Dispatchers.IO) {
            val conf = Properties()
            conf.load(
                InputStreamReader(
                    RaceAssist::class.java.classLoader.getResourceAsStream("MapColorDefault.properties")!!,
                    "UTF-8"
                )
            )
            Utils.mapColor = conf
        }
    }

    private fun settingDatabase() {
        if (Config.config.mySQL != null) {
            Class.forName("com.mysql.cj.jdbc.Driver")
            Database.connect(
                url = "jdbc:mysql://${Config.config.mySQL!!.url}",
                driver = "com.mysql.cj.jdbc.Driver",
                user = Config.config.mySQL!!.username,
                password = Config.config.mySQL!!.password,
            )

            transaction {
                SchemaUtils.create(BetList)
            }
        } else {
            Database.connect(
                url = "jdbc:sqlite:${plugin.dataFolder}${File.separator}RaceAssist.db",
                driver = "org.sqlite.JDBC"
            )

            transaction {
                SchemaUtils.create(BetList)
            }
        }

    }

    private fun setCommand() {

        val commandManager: LegacyPaperCommandManager<CommandSender> = LegacyPaperCommandManager.createNative(
            this,
            ExecutionCoordinator.asyncCoordinator()
        )


        if (commandManager.hasCapability(CloudBukkitCapabilities.ASYNCHRONOUS_COMPLETION)) {
            commandManager.registerAsynchronousCompletions()
        }

        // cloud 2's default formatter passes values to Matcher.appendReplacement, so a '$' in a value
        // (the id regex, or player input) throws "Illegal group reference". Replace placeholders literally.
        commandManager.captionFormatter { _, _, caption, variables ->
            variables.fold(caption) { text, variable -> text.replace("<${variable.key()}>", variable.value()) }
        }

        // Parsers and named suggestions must exist before the command classes that use them are parsed.
        IdParser.register(commandManager)

        val annotationParser = AnnotationParser(commandManager, CommandSender::class.java).installCoroutineSupport()
        // @CommandDescription values are translation keys. MinecraftHelp sends the translatable component and
        // Paper renders it in the reader's locale. Every @Argument without a description passes "" here.
        annotationParser.descriptionMapper { key -> if (key.isEmpty()) Description.empty() else RichDescription.translatable(key) }
        // Bukkit's /help describes the whole /ra tree with the first registered command's description, so set a neutral one
        annotationParser.registerBuilderDecorator { it.meta(BukkitCommandMeta.BUKKIT_DESCRIPTION, "RaceAssist commands") }

        with(annotationParser) {
            parse(CommandSuggestions())

            parse(AudienceJoinCommand())
            parse(AudienceLeaveCommand())
            parse(AudienceListCommand())

            parse(PlaceCentralCommand())
            parse(PlaceCreateCommand())
            parse(PlaceDegreeCommand())
            parse(PlaceFinishCommand())
            parse(PlaceReverseCommand())
            parse(PlaceSetCommand())
            parse(PlaceStaffCommand())

            parse(PlayerAddCommand())
            parse(PlayerDeleteCommand())
            parse(PlayerListCommand())
            parse(PlayerRemoveCommand())
            parse(PlayerReplacementCommand())

            parse(RaceStartCommand())
            parse(RaceStopCommand())
            parse(RaceDebugCommand())
            parse(RaceHorseCommand())

            parse(BetCanCommand())
            parse(BetDeleteCommand())
            parse(BetListCommand())
            parse(BetOpenCommand())
            parse(BetRateCommand())
            parse(BetRevertCommand())
            parse(BetPayCommand())
            parse(BetUnitCommand())

            parse(SettingCopyCommand())
            parse(SettingCreateCommand())
            parse(SettingDeleteCommand())
            parse(SettingLapCommand())
            parse(SettingPlaceIdCommand())
            parse(SettingReplacemcntCommand())
            parse(SettingStaffCommand())
            parse(SettingViewCommand())

            parse(ReloadCommand())

            parse(OwnerDeleteCommand())
            parse(HorseDetectCommand())

        }

        val helpCommand = HelpCommand()
        helpCommand.registerFeature(annotationParser)
        logger.info("command is registered")

    }

    private fun registerHttpApi() {
        // Check with the Bukkit API first: touching a MineAuth class without MineAuth throws NoClassDefFoundError
        if (server.pluginManager.getPlugin("MineAuth") == null) {
            logger.info("MineAuth is not installed; the HTTP API is disabled")
            return
        }
        httpApiRegistration = try {
            RaceAssistMineAuth.register(this)
        } catch (e: LinkageError) {
            // A MineAuth whose API does not match the version RaceAssist was built against
            logger.warning("MineAuth integration failed (incompatible MineAuth API?); the HTTP API is disabled: $e")
            null
        } catch (e: Exception) {
            // Any other failure gives up the HTTP API only, not the plugin
            logger.warning("MineAuth integration failed; the HTTP API is disabled: $e")
            null
        }
    }

    private fun registerEvents() {
        injectServer.pluginManager.registerSuspendingEvents(SetInsideCircuitEvent(), plugin)
        injectServer.pluginManager.registerSuspendingEvents(SetOutsideCircuitEvent(), plugin)
        injectServer.pluginManager.registerSuspendingEvents(SetCentralPointEvent(), plugin)
        injectServer.pluginManager.registerSuspendingEvents(HorseBreedEvent(), plugin)
        injectServer.pluginManager.registerSuspendingEvents(HorseKillEvent(), plugin)
        injectServer.pluginManager.registerSuspendingEvents(HorseTamedEvent(), plugin)
    }


    companion object {
        lateinit var api: RaceAssistAPI
            private set
    }

    override fun getBetManager(raceId: IdentifiableRaceId): BetManager? {
        if (!RaceUtils.existsRace(raceId)) return null
        return BetManager(raceId)
    }

    override fun getHorseManager(): HorseManager {
        return HorseManager()
    }

    override fun getPlaceManager(placeId: IdentifiablePlaceId): PlaceManager? {
        if (!RaceUtils.existsPlace(placeId)) return null
        // PLANE_VECTOR places have no implementation, so they get no manager
        if (RaceUtils.getPlaceType(placeId) == PlaceType.PLAIN) return PlaceManager.PlainPlaceManager(placeId)
        return null
    }


    override fun getRaceManager(raceId: IdentifiableRaceId): RaceManager? {
        if (!RaceUtils.existsRace(raceId)) return null
        return RaceManager(raceId)
    }

    override fun getDataManager(): DataManager {
        return DataManager()
    }

    override fun getPlaceType(placeId: IdentifiablePlaceId): PlaceType? {
        return RaceUtils.getPlaceType(placeId)
    }

}


