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
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import org.bukkit.command.CommandSender
import org.bukkit.entity.Horse
import org.bukkit.entity.Player

@Command("ra horse")
class OwnerDeleteCommand {
    @Command("ownerDelete")
    @Permission("raceassist.commands.horse.ownerdelete")
    @CommandDescription("raceassist.command.horse.owner_delete.description")
    fun removeOwner(sender: CommandSender) {
        if (sender !is Player) {
            sender.sendTranslated("raceassist.error.player_only")
            return
        }
        val entity = sender.getTargetEntity(10) ?: return sender.sendTranslated("raceassist.command.horse.owner_delete.no_target")
        if (entity !is Horse) {
            sender.sendTranslated("raceassist.command.horse.owner_delete.not_horse")
            return
        }
        if (entity.owner != sender) {
            sender.sendTranslated("raceassist.command.horse.owner_delete.not_owner")
            return
        }
        entity.owner = null
        sender.sendTranslated("raceassist.command.horse.owner_delete.success")
    }
}