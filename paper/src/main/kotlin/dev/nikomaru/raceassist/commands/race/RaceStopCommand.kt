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

package dev.nikomaru.raceassist.commands.race

import org.incendo.cloud.annotations.Argument
import org.incendo.cloud.annotations.Command
import org.incendo.cloud.annotations.CommandDescription
import org.incendo.cloud.annotations.Permission
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import dev.nikomaru.raceassist.utils.Utils.stop
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import org.bukkit.command.CommandSender

@Command("ra|raceassist race")
class RaceStopCommand {
    @Permission("raceassist.commands.race.stop")
    @Command("stop <operateRaceId>")
    @CommandDescription("raceassist.command.race.stop.description")
    suspend fun stop(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId
    ) {
        if (RaceAssist.api.getRaceManager(raceId)?.senderHasControlPermission(sender) != true) return
        stop.add(raceId.raceId)
        sender.sendTranslated("raceassist.command.race.stop.success")
    }
}