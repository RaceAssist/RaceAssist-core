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

package dev.nikomaru.raceassist.commands.audience

import net.kyori.adventure.text.Component
import org.incendo.cloud.annotations.Argument
import org.incendo.cloud.annotations.Command
import org.incendo.cloud.annotations.CommandDescription
import org.incendo.cloud.annotations.Permission
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.data.value.RaceId
import dev.nikomaru.raceassist.utils.Utils.audience
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated

@Command("ra|raceassist audience")
class AudienceLeaveCommand {
    @Permission("raceassist.commands.audience.leave")
    @Command("leave <raceId>")
    @CommandDescription("raceassist.command.audience.leave.description")
    fun leave(sender: CommandSender, @Argument(value = "raceId") raceId: RaceId) {
        if (sender !is Player) {
            sender.sendTranslated("raceassist.error.player_only")
            return
        }
        if (audience[raceId.raceId]?.remove(sender.uniqueId) != true) {
            sender.sendTranslated("raceassist.command.audience.leave.not_joined")
            return
        }
        sender.sendTranslated("raceassist.command.audience.leave.success")
    }
}