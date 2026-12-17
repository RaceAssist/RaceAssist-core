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
import org.incendo.cloud.annotations.CommandDescription
import org.incendo.cloud.annotations.Command
import org.incendo.cloud.annotations.Permission
import com.github.michaelbull.result.onFailure
import com.github.michaelbull.result.onSuccess
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.api.core.PlaceType
import dev.nikomaru.raceassist.data.files.RaceUtils
import dev.nikomaru.raceassist.games.race.PlainRaceJudgement
import dev.nikomaru.raceassist.games.race.RaceJudgement
import dev.nikomaru.raceassist.commands.utils.SuggestionId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import dev.nikomaru.raceassist.utils.Utils.stop
import kotlinx.coroutines.delay
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import net.kyori.adventure.text.minimessage.translation.Argument as MessageArgument
import org.bukkit.command.CommandSender
import java.util.concurrent.ConcurrentHashMap

@Command("ra|raceassist race")
class RaceStartCommand {

    companion object {
        // Race ids from start until the payout step ends; refuses a second start of the same race.
        val running: MutableSet<String> = ConcurrentHashMap.newKeySet()
        val stopPayment: MutableSet<String> = ConcurrentHashMap.newKeySet()
    }

    @Command("stopPayment <operateRaceId>")
    @CommandDescription("raceassist.command.race.stop_payment.description")
    suspend fun stopPayment(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
    ) {
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return

        if (raceId.raceId !in running) {
            sender.sendTranslated("raceassist.command.race.stop_payment.not_running")
            return
        }
        stopPayment.add(raceId.raceId)
        sender.sendTranslated("raceassist.race.payout.stopped")

    }

    @Permission("raceassist.commands.race.start")
    @Command("start <operateRaceId>")
    @CommandDescription("raceassist.command.race.start.description")
    suspend fun start(
        sender: CommandSender,
       @Argument(value = "operateRaceId") raceId: OperateRaceId,
    ) {
        val raceManager = RaceAssist.api.getRaceManager(raceId)
        if (raceManager?.senderHasControlPermission(sender) != true) return

        val key = raceId.raceId
        if (!running.add(key)) {
            sender.sendTranslated("raceassist.command.race.start.already_running")
            return
        }
        // Drop flags left by stop/stopPayment commands issued while this race was not running.
        stop.remove(key)
        stopPayment.remove(key)
        try {
            val raceJudgement: RaceJudgement = when (RaceUtils.getPlaceType(raceManager.getPlaceId())) {
                PlaceType.PLAIN -> PlainRaceJudgement(raceId, sender)
                else -> {
                    sender.sendTranslated("raceassist.command.race.start.unsupported_place")
                    return
                }
            }

            raceJudgement.initSetting().onSuccess {
                sender.sendTranslated("raceassist.command.race.start.init_done")
            }.onFailure {
                sender.sendTranslated("raceassist.command.race.start.init_failed")
                return
            }
            raceJudgement.raceSetting().onSuccess {
                sender.sendTranslated("raceassist.command.race.start.race_setting_done")
            }.onFailure {
                sender.sendTranslated("raceassist.command.race.start.race_setting_failed")
                return
            }
            raceJudgement.placeSetting().onSuccess {
                sender.sendTranslated("raceassist.command.race.start.place_setting_done")
            }.onFailure {
                sender.sendTranslated("raceassist.command.race.start.place_setting_failed")
                return
            }
            raceJudgement.audienceSetting()
            sender.sendTranslated("raceassist.command.race.start.audience_setting_done")

            raceJudgement.start()
            while (!raceJudgement.finished) {
                raceJudgement.calculate()
                raceJudgement.display()
            }

            raceJudgement.finish()
            if (raceJudgement.suspend) return
            sender.sendTranslated("raceassist.race.finish")
            if (raceJudgement.finishJockeys.isEmpty()) {
                sender.sendTranslated("raceassist.command.race.start.no_finishers")
                return
            }
            repeat(3) {
                sender.sendTranslated("raceassist.race.payout.countdown", MessageArgument.numeric("seconds", (3 - it) * 10))
                sender.sendTranslated("raceassist.race.payout.stop_hint", MessageArgument.string("race_id", raceId.toString()))
                delay(10000)
            }
            // A stop sent after the race ended, during the countdown, also cancels the payout
            if (key in stopPayment || key in stop) {
                sender.sendTranslated("raceassist.race.payout.stopped")
                sender.sendTranslated("raceassist.race.payout.manual_hint", MessageArgument.string("race_id", raceId.toString()))
                return
            }
            raceJudgement.payDividend()
        } finally {
            running.remove(key)
            stop.remove(key)
            stopPayment.remove(key)
        }
    }
}
