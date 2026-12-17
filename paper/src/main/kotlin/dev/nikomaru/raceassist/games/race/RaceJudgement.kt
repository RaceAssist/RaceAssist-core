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

package dev.nikomaru.raceassist.games.race

import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Ok
import com.github.michaelbull.result.Result
import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.api.core.manager.PlaceManager
import dev.nikomaru.raceassist.api.core.manager.RaceManager
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.games.race.error.InitSettingError
import dev.nikomaru.raceassist.games.race.error.PlaceSettingError
import dev.nikomaru.raceassist.games.race.error.RaceSettingError
import dev.nikomaru.raceassist.utils.RaceAudience
import dev.nikomaru.raceassist.utils.Utils
import dev.nikomaru.raceassist.utils.Utils.locale
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import java.util.*

abstract class RaceJudgement(open val raceId: IdentifiableRaceId, open val executor: CommandSender) {

    lateinit var placeId: IdentifiablePlaceId

    lateinit var raceManager: RaceManager
    lateinit var plainPlaceManager: PlaceManager.PlainPlaceManager

    lateinit var locale: Locale
    lateinit var replacement: HashMap<UUID, String>

    var finished = false

    val jockeys: ArrayList<Player> = ArrayList()
    var jockeyCount = 0

    val finishJockeys = arrayListOf<UUID>()

    val currentLap = hashMapOf<UUID, Int>()

    val currentRanking = hashMapOf<UUID, Int>() // without finish

    val time = hashMapOf<UUID, Long>()

    val audiences = RaceAudience()

    var suspend = false

    var limit = 0L

    var beforeTime = 0L

    fun initSetting(): Result<Unit, InitSettingError> {
        raceManager = RaceAssist.api.getRaceManager(raceId) ?: return Err(InitSettingError.RACE_MANAER_NOT_FOUND)
        placeId = raceManager.getPlaceId()
        plainPlaceManager = (RaceAssist.api.getPlaceManager(placeId) as PlaceManager.PlainPlaceManager?) ?: return Err(
            InitSettingError.PLACE_MANAER_NOT_FOUND
        )
        locale = executor.locale()
        return Ok(Unit)
    }

    abstract suspend fun raceSetting(): Result<Unit, RaceSettingError>


    abstract suspend fun placeSetting(): Result<Unit, PlaceSettingError>

    fun audienceSetting() {
        Utils.audience[raceId.raceId]?.forEach {
            audiences.add(Bukkit.getOfflinePlayer(it))
        }
        jockeys.forEach {
            audiences.add(it)
        }
        if (executor is Player) {
            audiences.add(executor as Player)
        }
    }

    abstract suspend fun start() // count

    abstract suspend fun calculate() // ここで演算を行い、currentRankingに格納する

    abstract suspend fun display() // calculateで書き込まれたcurrentRankingをもとに、表示する

    abstract suspend fun finish() // finish

    abstract suspend fun payDividend() // payDividend

}
