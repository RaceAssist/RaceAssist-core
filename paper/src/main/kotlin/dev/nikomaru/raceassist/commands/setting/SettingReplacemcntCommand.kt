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

package dev.nikomaru.raceassist.commands.setting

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

@Command("ra|raceassist setting")
@Permission("raceassist.commands.setting.replacement")
class SettingReplacemcntCommand {

    @Command("replacement set <operateRaceId> <playerName> <replacement>")
    @CommandDescription("raceassist.command.setting.replacement.set.description")
    suspend fun add(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String,
        @Argument(value = "replacement") replacement: String
    ) {
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return
        val player = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendTranslated("raceassist.error.player_not_found")

        raceManager.setReplacement(player.uniqueId, replacement)
        sender.sendTranslated(
            "raceassist.command.setting.replacement.set.success",
            MessageArgument.string("player", player.name.toString()),
            MessageArgument.string("replacement", replacement),
        )

    }

    @Command("replacement remove <operateRaceId> <playerName>")
    @CommandDescription("raceassist.command.setting.replacement.remove.description")
    suspend fun remove(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String
    ) {
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return
        val player = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendTranslated("raceassist.error.player_not_found")

        raceManager.removeReplacement(player.uniqueId)
        sender.sendTranslated("raceassist.command.setting.replacement.remove.success")
    }

    @Command("replacement delete <operateRaceId>")
    @CommandDescription("raceassist.command.setting.replacement.delete.description")
    suspend fun delete(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId
    ) {
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return

        raceManager.deleteReplacement()
        sender.sendTranslated("raceassist.command.setting.replacement.delete.success")

    }

    @Command("replacement list <operateRaceId>")
    @CommandDescription("raceassist.command.setting.replacement.list.description")
    suspend fun list(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId
    ) {
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return
        val replacement = raceManager.getReplacement()
        if (replacement.isEmpty()) {
            sender.sendTranslated("raceassist.command.setting.replacement.list.empty")
            return
        }
        replacement.forEach { (t, u) ->
            sender.sendTranslated(
                "raceassist.command.setting.replacement.list.entry",
                MessageArgument.string("player", Bukkit.getOfflinePlayer(t).name.toString()),
                MessageArgument.string("replacement", u),
            )
        }

    }

}