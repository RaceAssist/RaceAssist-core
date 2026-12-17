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
import org.incendo.cloud.annotation.specifier.Range
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated

@Command("ra|raceassist setting")
class SettingLapCommand {
    @Permission("raceassist.commands.setting.lap")
    @Command("lap <operateRaceId> <lap>")
    @CommandDescription("raceassist.command.setting.lap.description")
    suspend fun setLap(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
        @Argument(value = "lap") @Range(min = "1", max = "100") lap: Int
    ) {
        if (sender !is Player) {
            sender.sendTranslated("raceassist.error.player_only")
            return
        }

        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return

        if (lap < 1) {
            sender.sendTranslated("raceassist.command.setting.lap.too_small")
            return
        }
        raceManager.setLap(lap)
        sender.sendTranslated("raceassist.command.setting.lap.success")

    }
}