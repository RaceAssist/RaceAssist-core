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
import dev.nikomaru.raceassist.data.files.RaceUtils
import dev.nikomaru.raceassist.data.value.RaceId
import dev.nikomaru.raceassist.utils.Utils.audience
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import java.util.concurrent.ConcurrentHashMap
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument as MessageArgument

@Command("ra|raceassist audience")
class AudienceJoinCommand {
    @Permission("raceassist.commands.audience.join")
    @Command("join <raceId>")
    @CommandDescription("raceassist.command.audience.join.description")
    suspend fun join(
        sender: CommandSender,
        @Argument(value = "raceId") raceId: RaceId
    ) {
        if (sender !is Player) {
            sender.sendTranslated("raceassist.error.player_only")
            return
        }

        if (!RaceUtils.existsRace(raceId)) {
            sender.sendTranslated("raceassist.error.race_not_found", MessageArgument.string("race_id", raceId.toString()))
            return
        }
        if (!audience.computeIfAbsent(raceId.raceId) { ConcurrentHashMap.newKeySet() }.add(sender.uniqueId)) {
            sender.sendTranslated("raceassist.command.audience.join.already_joined")
            return
        }
        sender.sendTranslated("raceassist.command.audience.join.success")

    }
}