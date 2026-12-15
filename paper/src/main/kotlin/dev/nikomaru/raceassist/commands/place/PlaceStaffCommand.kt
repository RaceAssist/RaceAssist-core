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

package dev.nikomaru.raceassist.commands.place

import net.kyori.adventure.text.Component
import org.incendo.cloud.annotations.Argument
import org.incendo.cloud.annotations.Command
import org.incendo.cloud.annotations.Permission
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import dev.nikomaru.raceassist.utils.Utils.locale
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender

@Command("ra|raceassist place")
@Permission("raceassist.commands.place.staff")

class PlaceStaffCommand {
    @Command("staff add <operatePlaceId> <playerName>")
    fun addStaff(
        sender: CommandSender,
        @Argument(value = "operatePlaceId", suggestions = SuggestionId.OPERATE_PLACE_ID) placeId: IdentifiablePlaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String
    ) {

        if (RaceAssist.api.getPlaceManager(placeId)?.senderHasControlPermission(sender) != true) return

        val target = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendMessage(Component.translatable("raceassist.player-add-not-exist"))

        if (RaceAssist.api.getPlaceManager(placeId)?.addStaff(target) == true) {
            sender.sendMessage(Component.translatable("raceassist.add-staff"))
        } else {
            sender.sendMessage(Component.translatable("raceassist.already-added-staff"))
        }

    }

    @Command("staff remove <operatePlaceId> <playerName>")
    fun removeStaff(
        sender: CommandSender,
        @Argument(value = "operatePlaceId", suggestions = SuggestionId.OPERATE_PLACE_ID) placeId: IdentifiablePlaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String
    ) {
        if (RaceAssist.api.getPlaceManager(placeId)?.senderHasControlPermission(sender) != true) return

        val target = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendMessage(Component.translatable("raceassist.player-add-not-exist"))
        if (RaceAssist.api.getPlaceManager(placeId)?.getOwner() == target) {
            return sender.sendMessage(Component.translatable("raceassist.cant-remove-yourself-staff"))
        }

        if (RaceAssist.api.getPlaceManager(placeId)?.removeStaff(target) == true) {
            sender.sendMessage(Component.translatable("raceassist.delete-staff"))
        } else {
            sender.sendMessage(Component.translatable("raceassist.not-find-staff"))
        }

    }

    @Command("staff list <operatePlaceId>")
    fun listStaff(
        sender: CommandSender,
        @Argument(value = "operatePlaceId", suggestions = SuggestionId.OPERATE_PLACE_ID) placeId: IdentifiablePlaceId
    ) {
        if (RaceAssist.api.getPlaceManager(placeId)?.senderHasControlPermission(sender) != true) return
        RaceAssist.api.getPlaceManager(placeId)?.getStaffs()?.forEach {
            sender.sendMessage(it.name.toString())
        }
    }
}