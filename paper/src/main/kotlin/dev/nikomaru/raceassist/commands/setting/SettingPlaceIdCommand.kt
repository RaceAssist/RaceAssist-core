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

import org.incendo.cloud.annotations.Argument
import org.incendo.cloud.annotations.Command
import org.incendo.cloud.annotations.CommandDescription
import org.incendo.cloud.annotations.Permission
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import org.bukkit.command.CommandSender
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument as MessageArgument

@Command("ra|raceassist setting")
class SettingPlaceIdCommand {

    @Permission("raceassist.commands.setting.placeId")
    @Command("placeId <operateRaceId> <placeId>")
    @CommandDescription("raceassist.command.setting.place_id.description")
    suspend fun setPlaceId(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "placeId", suggestions = SuggestionId.PLACE_ID) placeId: IdentifiablePlaceId
    ) {
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return
        raceManager.setPlaceId(placeId)
        sender.sendTranslated(
            "raceassist.command.setting.place_id.success",
            MessageArgument.string("race_id", raceId.toString()),
            MessageArgument.string("place_id", placeId.toString()),
        )
    }

}