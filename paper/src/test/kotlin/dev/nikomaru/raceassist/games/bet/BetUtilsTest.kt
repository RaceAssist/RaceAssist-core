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

package dev.nikomaru.raceassist.games.bet

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BetUtilsTest {

    @Test
    fun paysThePoolAfterTheReturnRateSplitOverTheWinningBets() {
        assertEquals(3.0, BetUtils.calculateOdds(1000, 250, 75))
    }

    @Test
    fun roundsDownToTwoDecimals() {
        assertEquals(3.33, BetUtils.calculateOdds(1000, 300, 100))
    }

    @Test
    fun noBetOnTheJockeyDoesNotCrash() {
        assertTrue(BetUtils.calculateOdds(1000, 0, 75).isFinite())
        assertEquals(0.0, BetUtils.calculateOdds(0, 0, 75))
    }

    @Test
    fun payoutsNeverExceedThePool() {
        for (returnPercent in listOf(0, 50, 75, 90, 99, 100)) {
            for (pool in 1..600) {
                for (jockeyPool in 1..pool) {
                    val paid = BetUtils.payout(jockeyPool, BetUtils.calculateOdds(pool, jockeyPool, returnPercent))
                    assertTrue(paid <= pool, "pool $pool, jockeyPool $jockeyPool, returnPercent $returnPercent paid $paid")
                }
            }
        }
    }
}
