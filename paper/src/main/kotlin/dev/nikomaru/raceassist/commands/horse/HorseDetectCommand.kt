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

package dev.nikomaru.raceassist.commands.horse

import org.incendo.cloud.annotations.Command
import org.incendo.cloud.annotations.CommandDescription
import org.incendo.cloud.annotations.Permission
import dev.nikomaru.raceassist.games.horse.utlis.HorseUtils.isMatchStatus
import dev.nikomaru.raceassist.games.horse.utlis.HorseUtils.saveData
import dev.nikomaru.raceassist.utils.coroutines.minecraft
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.kyori.adventure.key.Key
import net.kyori.adventure.sound.Sound
import net.kyori.adventure.text.minimessage.translation.Argument
import org.bukkit.command.CommandSender
import org.bukkit.entity.Horse
import org.bukkit.entity.Player

@Command("ra horse")
class HorseDetectCommand {
    @Permission("raceassist.commands.horse.detect")
    @Command("detect")
    @CommandDescription("raceassist.command.horse.detect.description")
    suspend fun detectHorses(sender: CommandSender) {
        if (sender !is Player) {
            sender.sendTranslated("raceassist.error.player_only")
            return
        }
        lateinit var horses: List<Horse>
        lateinit var matchHorses: List<Horse>
        withContext(Dispatchers.minecraft) {
            horses = sender.getNearbyEntities(50.0, 50.0, 50.0).filterIsInstance<Horse>()
            matchHorses = horses.filter { it.isMatchStatus() }
        }

        sender.sendTranslated("raceassist.command.horse.detect.nearby", Argument.numeric("count", horses.size))
        sender.sendTranslated("raceassist.command.horse.detect.recordable", Argument.numeric("count", matchHorses.size))

        matchHorses.forEach {
            it.saveData()
        }

        if (matchHorses.isEmpty()) {
            sender.sendTranslated("raceassist.command.horse.detect.none")
        } else {
            sender.sendTranslated("raceassist.command.horse.detect.success")
            sender.playSound(Sound.sound(Key.key("block.note_block.bell"), Sound.Source.BLOCK, 1f, 1f))
        }
    }


}