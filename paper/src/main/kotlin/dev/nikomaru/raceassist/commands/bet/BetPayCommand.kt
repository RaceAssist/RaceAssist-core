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
import dev.nikomaru.raceassist.commands.race.RaceStartCommand
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import dev.nikomaru.raceassist.utils.Utils.locale
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument as MessageArgument

@Command("ra|raceassist bet")
class BetPayCommand {

    @Permission("raceassist.commands.bet.return.jockey")
    @Command("pay <operateRaceId> <playerName>")
    @CommandDescription("raceassist.command.bet.pay.description")
    suspend fun returnJockey(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String
    ) {
        val locale = sender.locale()
        val raceManager = RaceAssist.api.getRaceManager(raceId)
            ?: return sender.sendTranslated("raceassist.error.race_not_found", MessageArgument.string("race_id", raceId.toString()))
        if (!raceManager.senderHasControlPermission(sender)) return
        // A running race pays out by itself; stopPayment then waiting for the countdown hands the payout over
        if (raceId.raceId in RaceStartCommand.running) {
            sender.sendTranslated("raceassist.command.bet.pay.race_running", MessageArgument.string("race_id", raceId.toString()))
            return
        }
        val jockey = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendTranslated("raceassist.error.player_not_found")
        if (!raceManager.getJockeys().contains(jockey)) {
            sender.sendTranslated("raceassist.error.not_jockey", MessageArgument.string("player", jockey.name.toString()))
            return
        }
        if (!BetUtils.playerCanPay(raceId, BetUtils.getBetSum(raceId), sender)) return
        // Unpaid money was already reported, so the completion line would be wrong
        if (BetUtils.payDividend(jockey, raceId, sender, locale)) sender.sendTranslated("raceassist.command.bet.pay.success")
    }
}