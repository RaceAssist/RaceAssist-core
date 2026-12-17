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

package dev.nikomaru.raceassist.games.bet.commands

import net.kyori.adventure.text.Component
import org.incendo.cloud.annotations.*
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.games.bet.BetUtils
import dev.nikomaru.raceassist.data.database.BetList
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import dev.nikomaru.raceassist.utils.Utils.toUUID
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument as MessageArgument

@Command("ra|raceassist bet revert")
class BetRevertCommand {

    @Permission("raceassist.commands.bet.revert.row")
    @Command("row <operateRaceId> <uuid>")
    @CommandDescription("raceassist.command.bet.revert.row.description")
    suspend fun returnRow(
        sender: CommandSender,
        @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "uuid", suggestions = "betUniqueId") uuid: String
    ) {
        if (RaceAssist.api.getRaceManager(raceId)?.senderHasControlPermission(sender) != true) return
        revert(sender, raceId, BetList.rowUniqueId eq uuid.toUUID().toString())
    }

    @Permission("raceassist.commands.bet.revert.jockey")
    @Command("jockey <operateRaceId> <playerName>")
    @CommandDescription("raceassist.command.bet.revert.jockey.description")
    suspend fun returnJockey(
        sender: CommandSender,
        @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String
    ) {
        val raceManager = RaceAssist.api.getRaceManager(raceId)
            ?: return sender.sendTranslated("raceassist.error.race_not_found", MessageArgument.string("race_id", raceId.toString()))
        if (!raceManager.senderHasControlPermission(sender)) return
        val jockey = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendTranslated("raceassist.error.player_not_found")
        if (jockey !in raceManager.getJockeys()) {
            return sender.sendTranslated("raceassist.error.not_jockey", MessageArgument.string("player", jockey.name.toString()))
        }
        revert(sender, raceId, BetList.jockeyUniqueId eq jockey.uniqueId.toString())
    }

    @Permission("raceassist.commands.bet.revert.player")
    @Command("player <operateRaceId> <playerName>")
    @CommandDescription("raceassist.command.bet.revert.player.description")
    suspend fun returnPlayer(
        sender: CommandSender,
        @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String
    ) {
        if (RaceAssist.api.getRaceManager(raceId)?.senderHasControlPermission(sender) != true) return
        val player = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendTranslated("raceassist.error.player_not_found")
        revert(sender, raceId, BetList.playerUniqueId eq player.uniqueId.toString())
    }

    @Permission("raceassist.commands.bet.revert.all")
    @Command("all <operateRaceId>")
    @CommandDescription("raceassist.command.bet.revert.all.description")
    suspend fun returnAll(
        sender: CommandSender,
        @Argument(value = "operateRaceId") raceId: OperateRaceId
    ) {
        if (RaceAssist.api.getRaceManager(raceId)?.senderHasControlPermission(sender) != true) return
        revert(sender, raceId, null)
    }

    /** Refunds the race's bets that match [filter] (every bet when null), if the pool can pay them all. */
    private suspend fun revert(sender: CommandSender, raceId: IdentifiableRaceId, filter: Op<Boolean>?) {
        val race = BetList.raceId eq raceId.raceId
        // The pool check and the refund use the same condition, so the check covers exactly the refunded rows
        val where = if (filter == null) race else race and filter
        if (!BetUtils.playerCanPay(raceId, BetUtils.sumBets(where), sender)) return
        // Refused refunds were reported one by one, so the completion line would be wrong
        if (BetUtils.refundBets(raceId, sender, where)) sender.sendTranslated("raceassist.command.bet.revert.success")
    }
}
