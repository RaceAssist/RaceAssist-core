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

package dev.nikomaru.raceassist.web.model

import dev.nikomaru.raceassist.api.core.manager.PlacedBet
import dev.nikomaru.raceassist.data.database.BetListData
import kotlinx.serialization.Serializable
import org.bukkit.Bukkit
import java.time.ZoneId

/**
 * A bet that has not been paid out yet.
 * @property id the bet id
 * @property raceId the race the bet is on
 * @property player the player who placed the bet
 * @property jockey the jockey the bet is on
 * @property amount the amount paid
 * @property placedAt when the bet was placed (ISO 8601)
 */
@Serializable
data class BetResponse(
    val id: String,
    val raceId: String,
    val player: PlayerResponse,
    val jockey: PlayerResponse,
    val amount: Int,
    val placedAt: String,
)

/** GET /races/{raceId}/bets and GET /me/bets */
@Serializable
data class BetListResponse(val bets: List<BetResponse>)

/**
 * One bet to place.
 * @property jockey the UUID of the jockey to bet on
 * @property units the number of bet units (the amount paid is units × the race's bet unit)
 */
@Serializable
data class BetRequest(val jockey: String, val units: Int)

/**
 * POST /races/{raceId}/bets. The bets are placed together or not at all.
 * @property bets at most one entry per jockey
 */
@Serializable
data class PlaceBetsRequest(val bets: List<BetRequest>)

/**
 * A bet placed by POST /races/{raceId}/bets.
 * @property id the bet id
 * @property jockey the jockey the bet is on
 * @property amount the amount paid
 */
@Serializable
data class PlacedBetResponse(val id: String, val jockey: PlayerResponse, val amount: Int)

/**
 * The response to POST /races/{raceId}/bets.
 * @property raceId the race the bets are on
 * @property bets the placed bets
 * @property total the total amount paid
 */
@Serializable
data class PlaceBetsResponse(val raceId: String, val bets: List<PlacedBetResponse>, val total: Int)

fun BetListData.toResponse(): BetResponse = BetResponse(
    id = rowUniqueId.toString(),
    raceId = raceId,
    player = PlayerResponse.of(Bukkit.getOfflinePlayer(playerUniqueId)),
    jockey = PlayerResponse.of(Bukkit.getOfflinePlayer(jockeyUniqueId)),
    amount = betting,
    // Stored as the server's local time
    placedAt = timeStamp.atZone(ZoneId.systemDefault()).toOffsetDateTime().toString(),
)

fun PlacedBet.toResponse(): PlacedBetResponse = PlacedBetResponse(id.toString(), PlayerResponse.of(jockey), amount)
