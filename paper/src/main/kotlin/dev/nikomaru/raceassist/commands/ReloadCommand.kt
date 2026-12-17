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

package dev.nikomaru.raceassist.commands

import org.incendo.cloud.annotations.CommandDescription
import org.incendo.cloud.annotations.Command
import org.incendo.cloud.annotations.Permission
import dev.nikomaru.raceassist.api.core.manager.TranslateManager
import dev.nikomaru.raceassist.utils.files.Config
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import org.bukkit.command.CommandSender
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

@Command("ra|raceassist")
class ReloadCommand : KoinComponent {
    private val translateManager: TranslateManager by inject()

    @Command("reload")
    @Permission("raceassist.commands.reload")
    @CommandDescription("raceassist.command.reload.description")
    fun reload(sender: CommandSender) {
        Config.reload()
        translateManager.reload()
        sender.sendTranslated("raceassist.command.reload.success")
    }

}