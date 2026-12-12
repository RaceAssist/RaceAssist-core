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
import org.incendo.cloud.annotations.Regex
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.data.value.CommonId
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

@Command("ra|raceassist place")
class PlaceCreateCommand {

    @Permission("raceassist.commands.place.reverse")
    @Command("create <placeId>")
    suspend fun reverse(
        sender: CommandSender,
        @Argument(value = "placeId") @Regex(value = CommonId.ID_REGEX) placeId: IdentifiablePlaceId
    ) {
        if (sender !is Player) {
            sender.sendMessage(Component.translatable("raceassist.only-player-can-do-this"))
            return
        }

        RaceAssist.api.getDataManager().createPlace(placeId, sender)


        sender.sendMessage(Component.translatable("raceassist.place-created", Component.text(placeId.toString())))

    }
}