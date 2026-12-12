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

import org.bukkit.OfflinePlayer
import java.util.*

/**
 * The outcome of [BetManager.placeBets]: either the bets that were placed, or why none were.
 */
sealed interface PlaceBetsResult {

    /**
     * The bets were placed and paid for.
     * @property bets one entry per jockey that received at least one unit
     */
    data class Placed(val bets: List<PlacedBet>) : PlaceBetsResult {
        /** The total amount paid */
        val total: Int get() = bets.sumOf { it.amount }
    }

    /** Betting on this race is closed. */
    data object Closed : PlaceBetsResult

    /** A unit count is negative, or the total does not fit the amount column. */
    data object InvalidUnits : PlaceBetsResult

    /**
     * A bet names a player who is not a jockey of this race.
     * @property jockey the unknown jockey
     */
    data class UnknownJockey(val jockey: UUID) : PlaceBetsResult

    /** Every unit count is 0, so there is nothing to place. */
    data object NoBets : PlaceBetsResult

    /** The player cannot pay the total. */
    data object NoMoney : PlaceBetsResult
}

/**
 * One placed bet.
 * @property id the bet's row id
 * @property jockey the jockey the bet is on
 * @property amount the amount paid (units × bet unit)
 */
data class PlacedBet(val id: UUID, val jockey: OfflinePlayer, val amount: Int)
