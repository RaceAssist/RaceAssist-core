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

package dev.nikomaru.raceassist.commands.player

import net.kyori.adventure.text.Component
import org.incendo.cloud.annotations.Argument
import org.incendo.cloud.annotations.Command
import org.incendo.cloud.annotations.CommandDescription
import org.incendo.cloud.annotations.Permission
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import dev.nikomaru.raceassist.utils.Utils.locale
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument as MessageArgument

@Command("ra|raceassist player")
class PlayerRemoveCommand {
    @Permission("raceassist.commands.player.remove")
    @Command("remove <operateRaceId> <playerName>")
    @CommandDescription("raceassist.command.player.remove.description")
    suspend fun removePlayer(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String
    ) {
        val player = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendTranslated("raceassist.error.player_not_found")
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return
        raceManager.removeJockey(player)
        sender.sendTranslated("raceassist.command.player.remove.success", MessageArgument.string("race_id", raceId.toString()))

    }
}