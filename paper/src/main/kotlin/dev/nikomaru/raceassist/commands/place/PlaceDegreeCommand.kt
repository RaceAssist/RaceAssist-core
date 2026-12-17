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
import dev.nikomaru.raceassist.utils.Utils.getRaceDegree
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument as MessageArgument

@Command("ra|raceassist place")
class PlaceDegreeCommand {
    @Permission("raceassist.commands.place.degree")
    @Command("degree <operatePlaceId>")
    @CommandDescription("raceassist.command.place.degree.description")
    suspend fun degree(
        sender: CommandSender,
        @Argument(value = "operatePlaceId", suggestions = SuggestionId.OPERATE_PLAIN_PLACE_ID) placeId: IdentifiablePlaceId
    ) {
        if (sender !is Player) {
            sender.sendTranslated("raceassist.error.player_only")
            return
        }

        if (RaceAssist.api.getPlaceManager(placeId)?.senderHasControlPermission(sender) != true) return
        val placeManager = RaceAssist.api.getPlaceManager(placeId) as PlaceManager.PlainPlaceManager?
            ?: return sender.sendTranslated("raceassist.error.place_not_found")
        val centralXPoint = placeManager.getCentralPointX() ?: return sender.sendTranslated("raceassist.place.central_point_not_set")
        val centralYPoint =
            placeManager.getCentralPointY() ?: return sender.sendTranslated("raceassist.place.central_point_not_set")
        val reverse = placeManager.getReverse()
        val nowX = sender.location.blockX
        val nowY = sender.location.blockZ
        val relativeNowX = if (!reverse) nowX - centralXPoint else -1 * (nowX - centralXPoint)
        val relativeNowY = nowY - centralYPoint

        val degree = when (getRaceDegree(relativeNowY.toDouble(), relativeNowX.toDouble()).toInt()) {
            in 0..45 -> {
                0
            }

            in 46..135 -> {
                90
            }

            in 136..225 -> {
                180
            }

            in 226..315 -> {
                270
            }

            in 316..360 -> {
                0
            }

            else -> {
                0
            }
        }
        sender.sendTranslated("raceassist.command.place.degree.success", MessageArgument.numeric("degree", degree))
        placeManager.setGoalDegree(degree)

    }
}