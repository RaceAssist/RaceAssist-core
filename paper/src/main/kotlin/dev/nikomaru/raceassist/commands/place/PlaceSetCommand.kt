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
import dev.nikomaru.raceassist.api.core.manager.PlaceManager
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import dev.nikomaru.raceassist.utils.Utils.canSetInsideCircuit
import dev.nikomaru.raceassist.utils.Utils.canSetOutsideCircuit
import dev.nikomaru.raceassist.utils.Utils.circuitPlaceId
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated

@Command("ra|raceassist place")
class PlaceSetCommand {
    @Permission("raceassist.commands.place.set")
    @Command("set <operatePlaceId> <type>")
    @CommandDescription("raceassist.command.place.set.description")
    fun set(
        sender: CommandSender,
        @Argument(value = "operatePlaceId", suggestions = SuggestionId.OPERATE_PLACE_ID) placeId: IdentifiablePlaceId,
        @Argument(value = "type", suggestions = "placeType") type: String
    ) {
        if (sender !is Player) {
            sender.sendTranslated("raceassist.error.player_only")
            return
        }

        val placeManager = RaceAssist.api.getPlaceManager(placeId) as PlaceManager.PlainPlaceManager?
        if (placeManager?.senderHasControlPermission(sender) != true) return

        if (canSetOutsideCircuit[sender.uniqueId] != null || canSetInsideCircuit[sender.uniqueId] != null) {
            sender.sendTranslated("raceassist.command.place.set.already_in_setting_mode")
            return
        }
        if (type == "in") {
            canSetInsideCircuit[sender.uniqueId] = true
            sender.sendTranslated("raceassist.command.place.set.inside_mode")
        } else if (type == "out") {
            if (!placeManager.getInsideRaceExist()) {
                sender.sendTranslated("raceassist.command.place.set.inside_not_set")
                return
            }
            canSetOutsideCircuit[sender.uniqueId] = true
            sender.sendTranslated("raceassist.command.place.set.outside_mode")
        }
        circuitPlaceId[sender.uniqueId] = placeId
        sender.sendTranslated("raceassist.command.place.set.click_guide")
        sender.sendTranslated("raceassist.command.place.set.finish_guide")

    }
}