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
import org.incendo.cloud.annotations.Command
import org.incendo.cloud.annotations.CommandDescription
import org.incendo.cloud.annotations.Permission
import dev.nikomaru.raceassist.games.race.utils.InsideCircuit
import dev.nikomaru.raceassist.games.race.utils.OutsideCircuit
import dev.nikomaru.raceassist.utils.Utils.canSetInsideCircuit
import dev.nikomaru.raceassist.utils.Utils.canSetOutsideCircuit
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated

@Command("ra|raceassist place")
class PlaceFinishCommand {
    @Permission("raceassist.commands.place.finish")
    @Command("finish")
    @CommandDescription("raceassist.command.place.finish.description")
    suspend fun finish(sender: CommandSender) {
        if (sender !is Player) {
            sender.sendTranslated("raceassist.error.player_only")
            return
        }

        if (canSetOutsideCircuit[sender.uniqueId] == true && canSetInsideCircuit[sender.uniqueId] == true) {
            sender.sendTranslated("raceassist.command.place.finish.not_in_setting_mode")
            return
        }
        if (canSetInsideCircuit[sender.uniqueId] == true) {
            canSetInsideCircuit.remove(sender.uniqueId)
            InsideCircuit.finish(sender)
            sender.sendTranslated("raceassist.command.place.finish.inside")
        }
        if (canSetOutsideCircuit[sender.uniqueId] == true) {
            canSetOutsideCircuit.remove(sender.uniqueId)
            OutsideCircuit.finish(sender)
            sender.sendTranslated("raceassist.command.place.finish.outside")
        }

    }
}