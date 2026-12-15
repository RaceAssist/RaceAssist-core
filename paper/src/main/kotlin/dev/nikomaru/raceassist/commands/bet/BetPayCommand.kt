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
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import dev.nikomaru.raceassist.utils.Utils.locale
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender

@Command("ra|raceassist bet")
class BetPayCommand {

    @Permission("raceassist.commands.bet.return.jockey")
    @Command("pay <operateRaceId> <playerName>")
    @CommandDescription("払い戻し用のコマンド")
    suspend fun returnJockey(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String
    ) {
        val locale = sender.locale()
        val jockey = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendMessage(Component.translatable("raceassist.player-add-not-exist"))
        val raceManager = RaceAssist.api.getRaceManager(raceId)
            ?: return sender.sendMessage(Component.translatable("raceassist.no-exist-this-raceid-race", Component.text(raceId.toString())))
        if (!raceManager.getJockeys().contains(jockey)) {
            sender.sendMessage(Component.translatable("raceassist.player-not-jockey", Component.text(jockey.name.toString())))
            return
        }
        if (!BetUtils.playerCanPay(raceId, BetUtils.getBetSum(raceId), sender)) return
        BetUtils.payDividend(jockey, raceId, sender, locale)
        sender.sendMessage(Component.translatable("raceassist.finish-pay"))
    }
}