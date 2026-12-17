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
import dev.nikomaru.raceassist.data.files.RaceUtils
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument as MessageArgument
import java.util.*

@Command("ra|raceassist setting")
class SettingViewCommand {

    @Command("view <operateRaceId>")
    @CommandDescription("raceassist.command.setting.view.description")
    @Permission("raceassist.commands.setting.view")
    suspend fun view(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId
    ) {
        val raceManager = RaceAssist.api.getRaceManager(raceId) ?: return
        if (!raceManager.senderHasControlPermission(sender)) return
        val raceData = RaceUtils.getRaceConfig(raceId)
        val placeData = RaceUtils.getPlainPlaceConfig(raceData.placeId)
        sender.sendTranslated("raceassist.command.setting.view.race_id", MessageArgument.string("race_id", raceData.raceId.toString()))
        sender.sendTranslated("raceassist.command.setting.view.race_name", MessageArgument.string("name", raceData.raceName))
        sender.sendTranslated("raceassist.command.setting.view.owner", MessageArgument.string("owner", raceData.owner.name.toString()))
        sender.sendTranslated(
            "raceassist.command.setting.view.staff",
            MessageArgument.string("staff", raceData.staff.joinToString { it.name.toString() })
        )
        sender.sendTranslated(
            "raceassist.command.setting.view.jockeys",
            MessageArgument.string("jockeys", raceData.jockeys.joinToString { it.name.toString() })
        )
        sender.sendTranslated(
            "raceassist.command.setting.view.replacement",
            MessageArgument.string(
                "replacement",
                raceData.replacement.entries.joinToString { "${it.key.toName()} -> ${it.value}" }
            )
        )
        sender.sendTranslated("raceassist.command.setting.view.lap", MessageArgument.numeric("lap", raceData.lap))
        sender.sendTranslated("raceassist.command.setting.view.place_header")
        sender.sendTranslated("raceassist.command.setting.view.place_id", MessageArgument.string("place_id", raceData.placeId.toString()))
        sender.sendTranslated("raceassist.command.setting.view.central_x", MessageArgument.string("x", placeData.centralX.toString()))
        sender.sendTranslated("raceassist.command.setting.view.central_z", MessageArgument.string("z", placeData.centralY.toString()))
        sender.sendTranslated("raceassist.command.setting.view.reverse", MessageArgument.string("reverse", placeData.reverse.toString()))
        sender.sendTranslated("raceassist.command.setting.view.goal_degree", MessageArgument.numeric("degree", placeData.goalDegree))
        sender.sendTranslated("raceassist.command.setting.view.bet_header")
        sender.sendTranslated(
            "raceassist.command.setting.view.bet_available",
            MessageArgument.string("available", raceData.betConfig.available.toString())
        )
        sender.sendTranslated("raceassist.command.setting.view.bet_rate", MessageArgument.numeric("rate", raceData.betConfig.returnPercent))
        sender.sendTranslated("raceassist.command.setting.view.bet_unit", MessageArgument.numeric("unit", raceData.betConfig.betUnit))

    }

    private fun UUID.toName(): String {
        return Bukkit.getOfflinePlayer(this).name.toString()
    }
}