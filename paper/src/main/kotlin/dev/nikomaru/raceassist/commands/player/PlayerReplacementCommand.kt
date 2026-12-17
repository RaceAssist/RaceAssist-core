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

@Command("ra|raceassist player")
class PlayerReplacementCommand {

    @Permission("raceassist.commands.player.replacement")
    @Command("replacement set <operateRaceId> <playerName> <replacement>")
    @CommandDescription("raceassist.command.player.replacement.set.description")
    suspend fun setReplacement(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String,
        @Argument(value = "replacement") replacement: String
    ) {
        val player = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendTranslated("raceassist.error.player_not_found")
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return
        raceManager.addReplacement(player.uniqueId, replacement)
        sender.sendTranslated("raceassist.command.player.replacement.set.success")
    }

    @Permission("raceassist.commands.player.replacement")
    @Command("replacement remove <operateRaceId> <playerName>")
    @CommandDescription("raceassist.command.player.replacement.remove.description")
    suspend fun removeReplacement(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String
    ) {
        val player = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendTranslated("raceassist.error.player_not_found")
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return
        raceManager.removeReplacement(player.uniqueId)
        sender.sendTranslated("raceassist.command.player.replacement.remove.success")
    }
}