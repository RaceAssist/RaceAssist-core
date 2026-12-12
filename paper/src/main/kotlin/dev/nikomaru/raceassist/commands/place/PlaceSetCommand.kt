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
import dev.nikomaru.raceassist.api.core.manager.PlaceManager
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import dev.nikomaru.raceassist.utils.Utils.canSetInsideCircuit
import dev.nikomaru.raceassist.utils.Utils.canSetOutsideCircuit
import dev.nikomaru.raceassist.utils.Utils.circuitPlaceId
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

@Command("ra|raceassist place")
class PlaceSetCommand {
    @Permission("raceassist.commands.place.set")
    @Command("set <operatePlaceId> <type>")
    fun set(
        sender: CommandSender,
        @Argument(value = "operatePlaceId", suggestions = SuggestionId.OPERATE_PLACE_ID) placeId: IdentifiablePlaceId,
        @Argument(value = "type", suggestions = "placeType") type: String
    ) {
        if (sender !is Player) {
            sender.sendMessage("Only the player can do this.")
            return
        }

        val placeManager = RaceAssist.api.getPlaceManager(placeId) as PlaceManager.PlainPlaceManager?
        if (placeManager?.senderHasControlPermission(sender) != true) return

        if (canSetOutsideCircuit[sender.uniqueId] != null || canSetInsideCircuit[sender.uniqueId] != null) {
            sender.sendMessage(Component.translatable("raceassist.already-setting-mode"))
            return
        }
        if (type == "in") {
            canSetInsideCircuit[sender.uniqueId] = true
            sender.sendMessage(Component.translatable("raceassist.to-be-inside-set-mode"))
        } else if (type == "out") {
            if (!placeManager.getInsideRaceExist()) {
                sender.sendMessage(Component.translatable("raceassist.no-inside-course-set"))
                return
            }
            canSetOutsideCircuit[sender.uniqueId] = true
            sender.sendMessage(Component.translatable("raceassist.to-be-outside-set-mode"))
        }
        circuitPlaceId[sender.uniqueId] = placeId
        sender.sendMessage(Component.translatable("raceassist.to-click-left-start-right-finish"))
        sender.sendMessage(Component.translatable("raceassist.to-enter-finish-message"))

    }
}