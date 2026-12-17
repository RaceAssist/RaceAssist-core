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

package dev.nikomaru.raceassist.commands.race

import net.kyori.adventure.text.Component
import org.incendo.cloud.annotations.*
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import dev.nikomaru.raceassist.utils.Utils.locale
import dev.nikomaru.raceassist.utils.Utils.toLivingHorse
import dev.nikomaru.raceassist.utils.Utils.toOfflinePlayer
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.bukkit.entity.Horse
import org.bukkit.entity.Player
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument as MessageArgument

@Command("ra|raceassist race horse")
@Permission("raceassist.commands.race.horse")
class RaceHorseCommand {

    @Command("add <operateRaceId>")
    @CommandDescription("raceassist.command.race.horse.add.description")
    suspend fun addHorse(
        sender: CommandSender,
        @Argument(value = "operateRaceId") raceId: OperateRaceId
    ) {
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return
        if (sender !is Player) {
            sender.sendTranslated("raceassist.error.player_only")
            return
        }
        val horse = sender.getTargetEntity(10)
        if (horse == null) {
            sender.sendTranslated("raceassist.command.race.horse.add.no_entity")
            return
        } else if (horse !is Horse) {
            sender.sendTranslated("raceassist.command.race.horse.add.not_horse")
            return
        }
        val owner = horse.owner ?: return sender.sendTranslated("raceassist.command.race.horse.add.no_owner")

        raceManager.setHorse(owner.uniqueId, horse.uniqueId)
        sender.sendTranslated(
            "raceassist.command.race.horse.add.success",
            MessageArgument.string("race_id", raceId.toString()),
            MessageArgument.string("player", owner.name.toString()),
        )
    }

    @Command("remove <operateRaceId> <playerName>")
    @CommandDescription("raceassist.command.race.horse.remove.description")
    suspend fun removeHorse(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String
    ) {
        val player = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendTranslated("raceassist.error.player_not_found")
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return
        raceManager.removeHorse(player.uniqueId)
        sender.sendTranslated(
            "raceassist.command.race.horse.remove.success",
            MessageArgument.string("race_id", raceId.toString()),
            MessageArgument.string("player", player.name.toString()),
        )
    }

    @Command("list <operateRaceId>")
    @CommandDescription("raceassist.command.race.horse.list.description")
    suspend fun listHorse(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId
    ) {
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return
        val horses = raceManager.getHorse()
        if (horses.isEmpty()) {
            sender.sendTranslated("raceassist.command.race.horse.list.empty", MessageArgument.string("race_id", raceId.toString()))
            return
        }
        sender.sendTranslated("raceassist.command.race.horse.list.header", MessageArgument.string("race_id", raceId.toString()))
        horses.forEach { (player, horse) ->
            val livingHorse = horse.toLivingHorse()
            val playerName = MessageArgument.string("player", player.toOfflinePlayer().name.toString())
            if (livingHorse == null) {
                sender.sendTranslated("raceassist.command.race.horse.list.missing", playerName)
            } else {
                sender.sendTranslated(
                    "raceassist.command.race.horse.list.entry",
                    playerName,
                    MessageArgument.string("name", livingHorse.name),
                )
            }
        }
    }

    @Command("delete <operateRaceId>")
    @CommandDescription("raceassist.command.race.horse.delete.description")
    suspend fun deleteHorse(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId
    ) {
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return
        raceManager.deleteHorse()
        sender.sendTranslated("raceassist.command.race.horse.delete.success", MessageArgument.string("race_id", raceId.toString()))
    }

}