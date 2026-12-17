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

package dev.nikomaru.raceassist.api.core.manager

import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.api.core.PlaceType
import dev.nikomaru.raceassist.commands.race.RaceStartCommand
import dev.nikomaru.raceassist.data.files.RaceUtils
import dev.nikomaru.raceassist.data.files.RaceUtils.save
import dev.nikomaru.raceassist.data.plugin.BetConfig
import dev.nikomaru.raceassist.data.plugin.PlaceConfig
import dev.nikomaru.raceassist.data.plugin.RaceConfig
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.games.bet.BetUtils
import kotlinx.coroutines.sync.withLock
import org.bukkit.OfflinePlayer
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.awt.Polygon


class DataManager : KoinComponent {
    val plugin: RaceAssist by inject()

    /**
     * 新しい競技場を作成します。
     * @param placeId 競技場のID
     * @param owner 競技場のオーナー
     */
    suspend fun createPlace(placeId: IdentifiablePlaceId, owner: OfflinePlayer): Boolean {
        if (RaceUtils.existsPlace(placeId)) {
            return false
        }
        PlaceConfig.PlainPlaceConfig(
            PlaceType.PLAIN,
            placeId,
            placeId.placeId,
            null,
            null,
            null,
            0,
            false,
            Polygon(),
            Polygon(),
            null,
            owner,
            arrayListOf(owner)
        ).save()
        return true
    }

    /**
     * 新しいレースを作成します。
     * @param raceId レースのID
     * @param placeId レースが行われる競技場のID
     * @param owner レースのオーナー
     */

    suspend fun createRace(raceId: IdentifiableRaceId, placeId: IdentifiablePlaceId, owner: OfflinePlayer): Boolean {
        val raceConfig = RaceConfig(
            raceId = raceId,
            raceName = raceId.raceId,
            raceImageUrl = null,
            placeId = placeId,
            betConfig = BetConfig(),
            owner = owner,
            staff = arrayListOf(owner),
            jockeys = arrayListOf(),
            lap = 0,
            replacement = hashMapOf(),
            horse = hashMapOf()
        )
        if (!RaceUtils.createRaceConfig(raceConfig)) return false
        RaceManager.forget(raceId)
        BetManager.forget(raceId)
        return true
    }

    /**
     * Deletes a race that is not running and holds no money.
     *
     * Never call it through runBlocking on the server thread: a placement or payout may hold the lock it waits for while
     * that one waits for the server thread, which freezes the server.
     * @param raceId the race
     * @return false if the race is running (`/ra race start`), or if bets or pool money remain; refund or pay them out first
     */
    suspend fun deleteRace(raceId: IdentifiableRaceId): Boolean = betListMutex.withLock {
        // A running race still reads its config when it finishes and pays out
        if (raceId.raceId in RaceStartCommand.running) return false
        // Under the bet lock, so no bet lands between the check and the delete
        val balance = RaceAssist.api.getBetManager(raceId)?.getBalance() ?: 0.0
        if (BetUtils.getBetSum(raceId) > 0 || balance > 0) return false
        RaceUtils.deleteRaceConfig(raceId)
        RaceManager.forget(raceId)
        BetManager.forget(raceId)
        true
    }
}
