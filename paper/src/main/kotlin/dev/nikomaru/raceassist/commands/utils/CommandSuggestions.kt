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

package dev.nikomaru.raceassist.commands.utils

import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.api.core.PlaceType
import dev.nikomaru.raceassist.data.files.RaceUtils
import dev.nikomaru.raceassist.data.value.OperateRaceId
import dev.nikomaru.raceassist.data.value.PlaceId
import dev.nikomaru.raceassist.data.value.RaceId
import dev.nikomaru.raceassist.games.bet.BetUtils
import dev.nikomaru.raceassist.utils.translation.Translations.translate
import io.papermc.paper.command.brigadier.MessageComponentSerializer
import kotlinx.coroutines.runBlocking
import net.kyori.adventure.text.ComponentLike
import net.kyori.adventure.text.minimessage.translation.Argument
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.command.CommandSender
import org.bukkit.command.ConsoleCommandSender
import org.bukkit.entity.Player
import org.incendo.cloud.annotations.suggestion.Suggestions
import org.incendo.cloud.brigadier.suggestion.TooltipSuggestion
import org.incendo.cloud.context.CommandContext
import org.incendo.cloud.suggestion.Suggestion
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Named suggestion providers referenced by `@Argument(suggestions = ...)`.
 * Must be parsed before any command class that refers to them.
 *
 * Ids carry a tooltip rendered in the sender's locale. Paper asks for completions off the main thread
 * (AsyncTabCompleteEvent), so the file and database reads here do not stall the server.
 */
class CommandSuggestions {

    @Suggestions(SuggestionId.PLAYER_NAME)
    fun playerName(context: CommandContext<CommandSender>, input: String): List<Suggestion> {
        // In a race command, mark the race's jockeys
        val jockeys = context.optional<OperateRaceId>(RACE_ARGUMENT).orElse(null)
            ?.let { RaceAssist.api.getRaceManager(it) }?.getJockeys()?.map { it.uniqueId }.orEmpty()
        return Bukkit.getOnlinePlayers().map { player ->
            if (player.uniqueId in jockeys) {
                tooltip(context.sender(), player.name, "raceassist.suggestion.jockey")
            } else {
                Suggestion.suggestion(player.name)
            }
        }
    }

    @Suggestions(SuggestionId.RACE_ID)
    fun raceId(context: CommandContext<CommandSender>, input: String): List<Suggestion> = races(context.sender())

    @Suggestions(SuggestionId.OPERATE_RACE_ID)
    fun operateRaceId(context: CommandContext<CommandSender>, input: String): List<Suggestion> =
        races(context.sender(), operableOnly = true)

    @Suggestions(SuggestionId.PLACE_ID)
    fun placeId(context: CommandContext<CommandSender>, input: String): List<Suggestion> = places(context.sender())

    @Suggestions(SuggestionId.PLAIN_PLACE_ID)
    fun plainPlaceId(context: CommandContext<CommandSender>, input: String): List<Suggestion> =
        places(context.sender(), PlaceType.PLAIN)

    @Suggestions(SuggestionId.OPERATE_PLACE_ID)
    fun operatePlaceId(context: CommandContext<CommandSender>, input: String): List<Suggestion> =
        places(context.sender(), operableOnly = true)

    @Suggestions(SuggestionId.OPERATE_PLAIN_PLACE_ID)
    fun operatePlainPlaceId(context: CommandContext<CommandSender>, input: String): List<Suggestion> =
        places(context.sender(), PlaceType.PLAIN, operableOnly = true)

    @Suggestions("placeType")
    fun placeType(context: CommandContext<CommandSender>, input: String): List<String> = listOf("in", "out")

    @Suggestions("betType")
    fun betType(context: CommandContext<CommandSender>, input: String): List<String> = listOf("on", "off")

    @Suggestions("betUniqueId")
    suspend fun betUniqueId(context: CommandContext<CommandSender>, input: String): List<Suggestion> {
        val sender = context.sender()
        val raceId = context.optional<OperateRaceId>(RACE_ARGUMENT).orElse(null) ?: return emptyList()
        // The tooltip shows who bet how much, so only the race's staff get the rows
        val manager = RaceAssist.api.getRaceManager(raceId) ?: return emptyList()
        if (!canOperate(sender, manager::existStaff)) return emptyList()
        return BetUtils.listBetData(raceId).map { bet ->
            tooltip(
                sender, bet.rowUniqueId.toString(), "raceassist.suggestion.bet",
                Argument.string("player", nameOf(Bukkit.getOfflinePlayer(bet.playerUniqueId))),
                Argument.string("jockey", nameOf(Bukkit.getOfflinePlayer(bet.jockeyUniqueId))),
                Argument.numeric("amount", bet.betting),
            )
        }
    }

    companion object : KoinComponent {
        private val plugin: RaceAssist by inject()

        // Name of the race parameter in the commands that take a player or a bet of that race
        private const val RACE_ARGUMENT = "operateRaceId"

        fun raceIds(): List<String> = idsIn("RaceData")

        fun placeIds(): List<String> = idsIn("PlaceData")

        /**
         * Race ids, with the race's place and owner as the tooltip.
         * @param operableOnly only the races [sender] may operate
         */
        fun races(sender: CommandSender, operableOnly: Boolean = false): List<Suggestion> = raceIds().mapNotNull { id ->
            // Race managers share a cache, so each race file is read once.
            // A file that cannot be read loses its tooltip, not the whole list.
            val manager = runCatching { RaceAssist.api.getRaceManager(RaceId(id)) }.getOrNull()
                ?: return@mapNotNull if (operableOnly) null else Suggestion.suggestion(id)
            if (operableOnly && !canOperate(sender, manager::existStaff)) return@mapNotNull null
            tooltip(
                sender, id, "raceassist.suggestion.race",
                Argument.string("place_id", manager.getPlaceId().placeId),
                Argument.string("owner", nameOf(manager.getOwner())),
            )
        }

        /**
         * Place ids, with the place type and owner as the tooltip.
         * @param type only places of this type, or every place when null
         * @param operableOnly only the places [sender] may operate. Only plain places have a manager, so only they can be operated.
         */
        fun places(sender: CommandSender, type: PlaceType? = null, operableOnly: Boolean = false): List<Suggestion> {
            // One read per place file on every request: a PlaceManager is not cached and would read it twice.
            // A file that cannot be read loses its tooltip, not the whole list.
            val configs = runBlocking {
                placeIds().map { id -> id to runCatching { RaceUtils.getPlaceConfig(PlaceId(id)) }.getOrNull() }
            }
            return configs.mapNotNull { (id, config) ->
                when {
                    config == null -> if (type == null && !operableOnly) Suggestion.suggestion(id) else null
                    type != null && config.placeType != type -> null
                    // Same rule as PlainPlaceManager.existStaff
                    operableOnly && !(config.placeType == PlaceType.PLAIN &&
                        canOperate(sender) { it == config.owner || it in config.staff }) -> null
                    else -> tooltip(
                        sender, id, "raceassist.suggestion.place",
                        Argument.string("place_type", config.placeType.name),
                        Argument.string("owner", nameOf(config.owner)),
                    )
                }
            }
        }

        // Same rule as senderHasControlPermission, without its chat message: tab completion must stay silent.
        private fun canOperate(sender: CommandSender, isStaff: (OfflinePlayer) -> Boolean): Boolean =
            sender is ConsoleCommandSender || (sender is Player && isStaff(sender))

        /** [text] with [key], rendered in [sender]'s locale, as its tooltip. */
        private fun tooltip(sender: CommandSender, text: String, key: String, vararg args: ComponentLike): Suggestion =
            TooltipSuggestion.suggestion(text, MessageComponentSerializer.message().serialize(sender.translate(key, *args)))

        // A player the server has never seen has no name
        private fun nameOf(player: OfflinePlayer): String = player.name ?: player.uniqueId.toString()

        // Only .json: a .tmp left by a crashed atomic write is not an id
        private fun idsIn(directory: String): List<String> =
            plugin.dataFolder.resolve(directory).listFiles { file -> file.extension == "json" }
                ?.map { it.nameWithoutExtension }.orEmpty()
    }
}
