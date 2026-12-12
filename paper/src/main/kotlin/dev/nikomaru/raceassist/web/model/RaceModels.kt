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

import dev.nikomaru.raceassist.data.plugin.BetConfig
import dev.nikomaru.raceassist.data.plugin.RaceConfig
import dev.nikomaru.raceassist.games.race.RaceResultData
import kotlinx.serialization.Serializable
import org.bukkit.Bukkit

/**
 * The betting state of a race.
 * @property open whether bets are accepted now
 * @property unit the price of one bet unit
 * @property returnPercent the share of the pool paid back to winners, in percent
 */
@Serializable
data class BettingResponse(val open: Boolean, val unit: Int, val returnPercent: Int)

/**
 * A race in a list.
 * @property id the race id
 * @property name the race name
 * @property placeId the place the race is run on
 * @property betting the betting state
 */
@Serializable
data class RaceSummaryResponse(val id: String, val name: String, val placeId: String, val betting: BettingResponse)

/** GET /races */
@Serializable
data class RaceListResponse(val races: List<RaceSummaryResponse>)

/**
 * A jockey entered in a race.
 * @property player the jockey
 * @property displayName the name shown for the jockey in the race (the replacement name if one is set)
 * @property horse the UUID of the jockey's horse, if one is registered
 */
@Serializable
data class JockeyResponse(val player: PlayerResponse, val displayName: String?, val horse: String?)

/**
 * GET /races/{raceId}
 * @property id the race id
 * @property name the race name
 * @property imageUrl the image URL, if set
 * @property placeId the place the race is run on
 * @property owner the race's owner
 * @property staff the players who may run and edit the race
 * @property lap the number of laps
 * @property jockeys the entered jockeys
 * @property betting the betting state
 */
@Serializable
data class RaceResponse(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val placeId: String,
    val owner: PlayerResponse,
    val staff: List<PlayerResponse>,
    val lap: Int,
    val jockeys: List<JockeyResponse>,
    val betting: BettingResponse,
)

/**
 * The odds on one jockey.
 * @property jockey the jockey
 * @property pool the total amount bet on the jockey
 * @property odds the payout per 1 bet on the jockey if the jockey wins
 */
@Serializable
data class OddsEntryResponse(val jockey: PlayerResponse, val pool: Int, val odds: Double)

/**
 * GET /races/{raceId}/odds
 * @property raceId the race id
 * @property betting the betting state
 * @property pool the total amount bet on the race
 * @property entries the odds on each jockey
 */
@Serializable
data class OddsResponse(
    val raceId: String,
    val betting: BettingResponse,
    val pool: Int,
    val entries: List<OddsEntryResponse>,
)

/**
 * One finishing position.
 * @property rank the position, starting at 1
 * @property jockey the jockey
 * @property displayName the name shown for the jockey in the race
 * @property horse the UUID of the jockey's horse, if one was registered
 */
@Serializable
data class RankingEntryResponse(val rank: Int, val jockey: PlayerResponse, val displayName: String?, val horse: String?)

/**
 * GET /races/{raceId}/result: the last finished run of the race.
 * @property raceId the race id
 * @property startedAt when the run started (ISO 8601)
 * @property finishedAt when the run finished (ISO 8601)
 * @property suspended whether the run was stopped before every jockey finished
 * @property lap the number of laps
 * @property distance the race distance in blocks
 * @property ranking the finishing positions in order
 */
@Serializable
data class RaceResultResponse(
    val raceId: String,
    val startedAt: String,
    val finishedAt: String,
    val suspended: Boolean,
    val lap: Int,
    val distance: Int,
    val ranking: List<RankingEntryResponse>,
)

fun BetConfig.toResponse(): BettingResponse = BettingResponse(available, betUnit, returnPercent)

fun RaceConfig.toSummary(): RaceSummaryResponse =
    RaceSummaryResponse(raceId.raceId, raceName, placeId.placeId, betConfig.toResponse())

fun RaceConfig.toResponse(): RaceResponse = RaceResponse(
    id = raceId.raceId,
    name = raceName,
    imageUrl = raceImageUrl,
    placeId = placeId.placeId,
    owner = PlayerResponse.of(owner),
    staff = staff.map(PlayerResponse::of),
    lap = lap,
    jockeys = jockeys.map {
        JockeyResponse(PlayerResponse.of(it), replacement[it.uniqueId] ?: it.name, horse[it.uniqueId]?.toString())
    },
    betting = betConfig.toResponse(),
)

fun RaceResultData.toResponse(): RaceResultResponse = RaceResultResponse(
    raceId = raceId.raceId,
    startedAt = start.toOffsetDateTime().toString(),
    finishedAt = finish.toOffsetDateTime().toString(),
    suspended = suspend,
    lap = lap,
    distance = distance,
    ranking = result.toSortedMap().map { (rank, uuid) ->
        // The result keeps the names from race time; fall back to the server's name cache
        val name = uuidToName[uuid] ?: Bukkit.getOfflinePlayer(uuid).name
        RankingEntryResponse(rank, PlayerResponse(uuid.toString(), name), replacement[uuid] ?: name, horse[uuid]?.toString())
    },
)
