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
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import dev.nikomaru.raceassist.utils.Utils.locale
import org.bukkit.command.CommandSender
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument as MessageArgument

@Command("ra|raceassist bet")
class BetCanCommand {
    @Permission("raceassist.commands.bet.can")
    @Command("can <operateRaceId> <type>")
    @CommandDescription("raceassist.command.bet.can.description")
    fun changeBetAvailable(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "type", suggestions = "betType") type: String
    ) {
        if (RaceAssist.api.getRaceManager(raceId)?.senderHasControlPermission(sender) != true) return
        val available = if (type == "on") true else if (type == "off") false else return
        changeBetAvailable(raceId, sender, available)
    }

    private fun changeBetAvailable(raceId: IdentifiableRaceId, sender: CommandSender, available: Boolean) {
        RaceAssist.api.getBetManager(raceId)!!.setAvailable(available)
        if (available) {
            // 賭けを有効化
            sender.sendTranslated("raceassist.command.bet.can.enabled", MessageArgument.string("race_id", raceId.toString()))
        } else {
            // 賭けを無効化
            sender.sendTranslated("raceassist.command.bet.can.disabled", MessageArgument.string("race_id", raceId.toString()))
        }

    }

}