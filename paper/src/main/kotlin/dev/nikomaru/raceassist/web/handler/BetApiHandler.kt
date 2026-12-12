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

import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.api.VaultAPI
import dev.nikomaru.raceassist.api.core.manager.PlaceBetsResult
import dev.nikomaru.raceassist.api.core.manager.RaceManager
import dev.nikomaru.raceassist.data.files.RaceUtils
import dev.nikomaru.raceassist.games.bet.BetUtils
import dev.nikomaru.raceassist.utils.coroutines.minecraft
import dev.nikomaru.raceassist.web.model.BetListResponse
import dev.nikomaru.raceassist.web.model.PlaceBetsRequest
import dev.nikomaru.raceassist.web.model.PlaceBetsResponse
import dev.nikomaru.raceassist.web.model.toResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import party.morino.mineauth.api.annotations.Authenticated
import party.morino.mineauth.api.annotations.Body
import party.morino.mineauth.api.annotations.Caller
import party.morino.mineauth.api.annotations.Get
import party.morino.mineauth.api.annotations.Path
import party.morino.mineauth.api.annotations.Post
import party.morino.mineauth.api.auth.Principal
import party.morino.mineauth.api.http.HttpError
import party.morino.mineauth.api.http.HttpStatus
import party.morino.mineauth.api.http.Response
import java.util.*

/**
 * Bets. Only player tokens are accepted: a bet is always placed by, and paid by, the player who signed in.
 *
 * Refers to mineauth-api classes, so create it only after checking that MineAuth is installed.
 */
class BetApiHandler {

    /**
     * GET /races/{raceId}/bets: every unpaid bet on the race, for the race's owner and staff (like `/ra bet list`).
     * @throws HttpError 404 when the race does not exist, 403 when the caller is not the race's owner or staff
     */
    @Get("/races/{raceId}/bets")
    @Authenticated(permission = ApiPermissions.LIST_RACE_BETS)
    suspend fun listRaceBets(@Caller caller: Principal.User, @Path("raceId") raceId: String): BetListResponse {
        val id = existingRaceId(raceId)
        // Read the race file instead of creating a RaceManager on this HTTP thread: its constructor reloads the shared
        // race cache and could drop a staff edit whose save is still pending
        if (!RaceManager.isStaff(RaceUtils.getRaceConfig(id), caller.offlinePlayer)) {
            throw httpError(HttpStatus.FORBIDDEN, "Only the race's owner and staff can list its bets", "not_race_staff")
        }
        return BetListResponse(BetUtils.listBetData(id).map { it.toResponse() })
    }

    /**
     * POST /races/{raceId}/bets: places bets for the signed-in player, who pays for them.
     *
     * The bets go through [dev.nikomaru.raceassist.api.core.manager.BetManager.placeBets], the same checks as the
     * betting GUI, and are placed together or not at all.
     * @throws HttpError 404 unknown race, 409 betting closed, 422 invalid bets or not enough money,
     *   503 no economy plugin
     */
    @Post("/races/{raceId}/bets")
    @Authenticated(permission = ApiPermissions.PLACE_BETS)
    suspend fun placeBets(
        @Caller caller: Principal.User,
        @Path("raceId") raceId: String,
        @Body request: PlaceBetsRequest,
    ): Response<PlaceBetsResponse> {
        val id = existingRaceId(raceId)
        val units = request.unitsByJockey()
        if (!VaultAPI.hasEconomy()) {
            throw httpError(HttpStatus.SERVICE_UNAVAILABLE, "No economy plugin is available", "economy_unavailable")
        }
        // The GUI places bets on the server thread; so does this, so the balance check and the withdrawals of two
        // requests cannot interleave
        val result = withContext(Dispatchers.minecraft) {
            RaceAssist.api.getBetManager(id)?.placeBets(caller.offlinePlayer, units)
        } ?: throw raceNotFound(raceId)
        return when (result) {
            // Every argument is passed; see httpError for why mineauth-api defaults must not be used
            is PlaceBetsResult.Placed -> Response.of(
                PlaceBetsResponse(id.raceId, result.bets.map { it.toResponse() }, result.total),
                null,
                null,
                HttpStatus.CREATED,
                emptyMap(),
            )
            PlaceBetsResult.Closed ->
                throw httpError(HttpStatus.CONFLICT, "Betting on race $raceId is closed", "betting_closed")
            PlaceBetsResult.NoBets ->
                throw invalidBets("At least one bet needs more than 0 units", "no_bets")
            PlaceBetsResult.InvalidUnits ->
                throw invalidBets("Units must not be negative, and the total must fit in a 32-bit integer", "invalid_units")
            is PlaceBetsResult.UnknownJockey ->
                throw invalidBets("${result.jockey} is not a jockey of race $raceId", "unknown_jockey")
            PlaceBetsResult.NoMoney ->
                throw invalidBets("Not enough money to pay for the bets", "insufficient_funds")
        }
    }

    /** GET /me/bets: the signed-in player's unpaid bets on every race. */
    @Get("/me/bets")
    @Authenticated
    suspend fun listMyBets(@Caller caller: Principal.User): BetListResponse =
        BetListResponse(BetUtils.listPlayerBetData(caller.uuid).map { it.toResponse() })

    private fun PlaceBetsRequest.unitsByJockey(): Map<UUID, Int> {
        val units = LinkedHashMap<UUID, Int>()
        bets.forEach { bet ->
            val jockey = runCatching { UUID.fromString(bet.jockey) }.getOrNull()
                ?: throw invalidBets("Not a UUID: ${bet.jockey}", "invalid_jockey")
            if (units.put(jockey, bet.units) != null) {
                throw invalidBets("More than one bet on $jockey", "duplicate_jockey")
            }
        }
        return units
    }

    private fun invalidBets(message: String, code: String): HttpError =
        httpError(HttpStatus.UNPROCESSABLE_ENTITY, message, code)
}
