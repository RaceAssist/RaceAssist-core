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
import org.incendo.cloud.annotations.Regex
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.data.files.RaceUtils
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.CommonId
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.data.value.PlaceId
import dev.nikomaru.raceassist.data.value.RaceId
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated

@Command("ra|raceassist setting")
class SettingCreateCommand {
    @Permission("raceassist.commands.setting.create")
    @Command("create <raceId> <placeId>")
    @CommandDescription("raceassist.command.setting.create.description")
    suspend fun create(
        sender: CommandSender,
        @Argument(value = "raceId") @Regex(value = CommonId.ID_REGEX) raceId: RaceId,
        @Argument(value = "placeId", suggestions = SuggestionId.PLACE_ID) placeId: PlaceId
    ) {
        if (sender !is Player) {
            sender.sendTranslated("raceassist.error.player_only")
            return
        }
        if (!RaceUtils.existsPlace(placeId)) {
            sender.sendTranslated("raceassist.error.place_not_found")
            return
        }
        if (!RaceAssist.api.getDataManager().createRace(raceId, placeId, sender)) {
            sender.sendTranslated("raceassist.error.race_already_exists")
            return
        }
        sender.sendTranslated("raceassist.command.setting.create.success")

    }
}