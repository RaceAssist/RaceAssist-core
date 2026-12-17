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
import org.incendo.cloud.annotations.Argument
import org.incendo.cloud.annotations.CommandDescription
import org.incendo.cloud.annotations.Command
import org.incendo.cloud.annotations.Permission
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.games.bet.BetUtils
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import dev.nikomaru.raceassist.utils.Utils.locale
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument as MessageArgument

@Command("ra|raceassist bet")
class BetListCommand {
    @Permission("raceassist.commands.bet.list")
    @Command("list <operateRaceId>")
    @CommandDescription("raceassist.command.bet.list.description")
    suspend fun list(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId
    ) {
        if (RaceAssist.api.getRaceManager(raceId)?.senderHasControlPermission(sender) != true) return
        val list = BetUtils.listBetData(raceId)
        if (list.isEmpty()) {
            sender.sendTranslated("raceassist.bet.no_bets")
            return
        }
        list.forEach {
            val jockeyName = Bukkit.getOfflinePlayer(it.jockeyUniqueId).name
            val betPlayerName = Bukkit.getOfflinePlayer(it.playerUniqueId).name
            sender.sendTranslated(
                "raceassist.command.bet.list.entry",
                MessageArgument.string("bet_id", it.rowUniqueId.toString()),
                MessageArgument.string("time", it.timeStamp.toString()),
                MessageArgument.string("player", betPlayerName.toString()),
                MessageArgument.string("jockey", jockeyName.toString()),
                MessageArgument.numeric("amount", it.betting),
            )
        }
    }
}