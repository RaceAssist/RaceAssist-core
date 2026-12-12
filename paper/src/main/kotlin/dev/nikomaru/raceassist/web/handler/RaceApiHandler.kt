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

package dev.nikomaru.raceassist.web.handler

import dev.nikomaru.raceassist.commands.utils.CommandSuggestions
import dev.nikomaru.raceassist.data.files.RaceUtils
import dev.nikomaru.raceassist.data.value.RaceId
import dev.nikomaru.raceassist.games.bet.BetUtils
import dev.nikomaru.raceassist.web.model.OddsEntryResponse
import dev.nikomaru.raceassist.web.model.OddsResponse
import dev.nikomaru.raceassist.web.model.PlayerResponse
import dev.nikomaru.raceassist.web.model.RaceListResponse
import dev.nikomaru.raceassist.web.model.RaceResponse
import dev.nikomaru.raceassist.web.model.RaceResultResponse
import dev.nikomaru.raceassist.web.model.toResponse
import dev.nikomaru.raceassist.web.model.toSummary
import party.morino.mineauth.api.annotations.Get
import party.morino.mineauth.api.annotations.Path
import party.morino.mineauth.api.annotations.Public
import party.morino.mineauth.api.http.HttpError
import party.morino.mineauth.api.http.HttpStatus
import java.util.logging.Logger

/**
 * Races: their settings, odds and results. Read only: races are set up and run in game.
 *
 * Refers to mineauth-api classes, so create it only after checking that MineAuth is installed.
 */
class RaceApiHandler(private val logger: Logger) {

    /** GET /races */
    @Get("/races")
    @Public(reason = "Races are visible to every player in game")
    suspend fun listRaces(): RaceListResponse = RaceListResponse(
        CommandSuggestions.raceIds().mapNotNull { id ->
            readOrSkip(logger, "race", id) { RaceUtils.getRaceConfig(RaceId(id)).toSummary() }
        }
    )

    /**
     * GET /races/{raceId}
     * @throws HttpError 404 when the race does not exist
     */
    @Get("/races/{raceId}")
    @Public(reason = "Races are visible to every player in game")
    suspend fun getRace(@Path("raceId") raceId: String): RaceResponse =
        RaceUtils.getRaceConfig(existingRaceId(raceId)).toResponse()

    /**
     * GET /races/{raceId}/odds: the odds the betting GUI shows.
     *
     * Computed from the race file and the bet table only. It runs on HTTP threads and is public, so it must not
     * create a BetManager or RaceManager, whose constructors load shared caches.
     * @throws HttpError 404 when the race does not exist
     */
    @Get("/races/{raceId}/odds")
    @Public(reason = "Every player sees the odds in the betting GUI")
    suspend fun getOdds(@Path("raceId") raceId: String): OddsResponse {
        val id = existingRaceId(raceId)
        val config = RaceUtils.getRaceConfig(id)
        val pool = BetUtils.getBetSum(id)
        val entries = config.jockeys.map {
            val jockeyPool = BetUtils.getJockeyBetSum(id, it)
            OddsEntryResponse(
                PlayerResponse.of(it),
                jockeyPool,
                BetUtils.calculateOdds(pool, jockeyPool, config.betConfig.returnPercent),
            )
        }
        return OddsResponse(id.raceId, config.betConfig.toResponse(), pool, entries)
    }

    /**
     * GET /races/{raceId}/result: the result of the race's last finished run.
     * @throws HttpError 404 when the race does not exist or has no result yet
     */
    @Get("/races/{raceId}/result")
    @Public(reason = "Results are announced to every player in game")
    suspend fun getResult(@Path("raceId") raceId: String): RaceResultResponse =
        RaceUtils.getRaceResult(existingRaceId(raceId))?.toResponse()
            ?: throw httpError(HttpStatus.NOT_FOUND, "Race $raceId has no result yet", "result_not_found")
}
