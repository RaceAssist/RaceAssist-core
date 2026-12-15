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
import dev.nikomaru.raceassist.data.database.BetList
import dev.nikomaru.raceassist.data.value.PlaceId
import dev.nikomaru.raceassist.data.value.RaceId
import kotlinx.coroutines.Dispatchers
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.command.CommandSender
import org.bukkit.command.ConsoleCommandSender
import org.bukkit.entity.Player
import org.incendo.cloud.annotations.suggestion.Suggestions
import org.incendo.cloud.context.CommandContext
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.experimental.newSuspendedTransaction
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Named suggestion providers referenced by `@Argument(suggestions = ...)`.
 * Must be parsed before any command class that refers to them.
 */
class CommandSuggestions {

    @Suggestions(SuggestionId.PLAYER_NAME)
    fun playerName(context: CommandContext<CommandSender>, input: String): List<String> =
        Bukkit.getOnlinePlayers().map { it.name }

    @Suggestions(SuggestionId.RACE_ID)
    fun raceId(context: CommandContext<CommandSender>, input: String): List<String> = raceIds()

    @Suggestions(SuggestionId.OPERATE_RACE_ID)
    fun operateRaceId(context: CommandContext<CommandSender>, input: String): List<String> =
        operateRaceIds(context.sender())

    @Suggestions(SuggestionId.PLACE_ID)
    fun placeId(context: CommandContext<CommandSender>, input: String): List<String> = placeIds()

    @Suggestions(SuggestionId.PLAIN_PLACE_ID)
    fun plainPlaceId(context: CommandContext<CommandSender>, input: String): List<String> =
        placeIds(PlaceType.PLAIN)

    @Suggestions(SuggestionId.PLANE_VECTOR_PLACE_ID)
    fun planeVectorPlaceId(context: CommandContext<CommandSender>, input: String): List<String> =
        placeIds(PlaceType.PLANE_VECTOR)

    @Suggestions(SuggestionId.OPERATE_PLACE_ID)
    fun operatePlaceId(context: CommandContext<CommandSender>, input: String): List<String> =
        operatePlaceIds(context.sender())

    @Suggestions(SuggestionId.OPERATE_PLAIN_PLACE_ID)
    fun operatePlainPlaceId(context: CommandContext<CommandSender>, input: String): List<String> =
        operatePlaceIds(context.sender(), PlaceType.PLAIN)

    @Suggestions(SuggestionId.OPERATE_PLANE_VECTOR_PLACE_ID)
    fun operatePlaneVectorPlaceId(context: CommandContext<CommandSender>, input: String): List<String> =
        operatePlaceIds(context.sender(), PlaceType.PLANE_VECTOR)

    @Suggestions("placeType")
    fun placeType(context: CommandContext<CommandSender>, input: String): List<String> = listOf("in", "out")

    @Suggestions("betType")
    fun betType(context: CommandContext<CommandSender>, input: String): List<String> = listOf("on", "off")

    @Suggestions("betUniqueId")
    suspend fun betUniqueId(context: CommandContext<CommandSender>, input: String): List<String> =
        newSuspendedTransaction(Dispatchers.IO) {
            BetList.selectAll().map { it[BetList.rowUniqueId] }
        }

    companion object : KoinComponent {
        private val plugin: RaceAssist by inject()

        fun raceIds(): List<String> = idsIn("RaceData")

        fun placeIds(type: PlaceType? = null): List<String> =
            idsIn("PlaceData").filter { type == null || RaceAssist.api.getPlaceType(PlaceId(it)) == type }

        fun operateRaceIds(sender: CommandSender): List<String> = raceIds().filter { id ->
            val manager = RaceAssist.api.getRaceManager(RaceId(id)) ?: return@filter false
            canOperate(sender, manager::existStaff)
        }

        fun operatePlaceIds(sender: CommandSender, type: PlaceType? = null): List<String> = placeIds(type).filter { id ->
            val manager = RaceAssist.api.getPlaceManager(PlaceId(id)) ?: return@filter false
            canOperate(sender, manager::existStaff)
        }

        // Same rule as senderHasControlPermission, without its chat message: tab completion must stay silent.
        private fun canOperate(sender: CommandSender, isStaff: (OfflinePlayer) -> Boolean): Boolean =
            sender is ConsoleCommandSender || (sender is Player && isStaff(sender))

        private fun idsIn(directory: String): List<String> =
            plugin.dataFolder.resolve(directory).listFiles()?.map { it.nameWithoutExtension }.orEmpty()
    }
}
