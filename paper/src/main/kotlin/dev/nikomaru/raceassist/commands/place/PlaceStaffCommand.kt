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
import org.incendo.cloud.annotations.CommandDescription
import org.incendo.cloud.annotations.Permission
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import dev.nikomaru.raceassist.utils.Utils.locale
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated

@Command("ra|raceassist place")
@Permission("raceassist.commands.place.staff")

class PlaceStaffCommand {
    @Command("staff add <operatePlaceId> <playerName>")
    @CommandDescription("raceassist.command.place.staff.add.description")
    fun addStaff(
        sender: CommandSender,
        @Argument(value = "operatePlaceId", suggestions = SuggestionId.OPERATE_PLACE_ID) placeId: IdentifiablePlaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String
    ) {

        if (RaceAssist.api.getPlaceManager(placeId)?.senderHasControlPermission(sender) != true) return

        val target = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendTranslated("raceassist.error.player_not_found")

        if (RaceAssist.api.getPlaceManager(placeId)?.addStaff(target) == true) {
            sender.sendTranslated("raceassist.staff.added")
        } else {
            sender.sendTranslated("raceassist.staff.already_added")
        }

    }

    @Command("staff remove <operatePlaceId> <playerName>")
    @CommandDescription("raceassist.command.place.staff.remove.description")
    fun removeStaff(
        sender: CommandSender,
        @Argument(value = "operatePlaceId", suggestions = SuggestionId.OPERATE_PLACE_ID) placeId: IdentifiablePlaceId,
        @Argument(value = "playerName", suggestions = SuggestionId.PLAYER_NAME) playerName: String
    ) {
        if (RaceAssist.api.getPlaceManager(placeId)?.senderHasControlPermission(sender) != true) return

        val target = Bukkit.getOfflinePlayerIfCached(playerName)
            ?: return sender.sendTranslated("raceassist.error.player_not_found")
        if (RaceAssist.api.getPlaceManager(placeId)?.getOwner() == target) {
            return sender.sendTranslated("raceassist.staff.cannot_remove_owner")
        }

        if (RaceAssist.api.getPlaceManager(placeId)?.removeStaff(target) == true) {
            sender.sendTranslated("raceassist.staff.removed")
        } else {
            sender.sendTranslated("raceassist.staff.not_found")
        }

    }

    @Command("staff list <operatePlaceId>")
    @CommandDescription("raceassist.command.place.staff.list.description")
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