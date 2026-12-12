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
import dev.nikomaru.raceassist.data.value.PlaceId
import dev.nikomaru.raceassist.web.model.PlaceListResponse
import dev.nikomaru.raceassist.web.model.PlaceResponse
import dev.nikomaru.raceassist.web.model.toResponse
import dev.nikomaru.raceassist.web.model.toSummary
import party.morino.mineauth.api.annotations.Get
import party.morino.mineauth.api.annotations.Path
import party.morino.mineauth.api.annotations.Public
import java.util.logging.Logger

/**
 * Places (race tracks). Read only: places are edited in game, where the track is drawn.
 *
 * Refers to mineauth-api classes, so create it only after checking that MineAuth is installed.
 */
class PlaceApiHandler(private val logger: Logger) {

    /** GET /places */
    @Get("/places")
    @Public(reason = "Places are visible to every player in game")
    suspend fun listPlaces(): PlaceListResponse = PlaceListResponse(
        CommandSuggestions.placeIds().mapNotNull { id ->
            readOrSkip(logger, "place", id) { RaceUtils.getPlaceConfig(PlaceId(id)).toSummary() }
        }
    )

    /**
     * GET /places/{placeId}
     * @throws party.morino.mineauth.api.http.HttpError 404 when the place does not exist
     */
    @Get("/places/{placeId}")
    @Public(reason = "Places are visible to every player in game")
    suspend fun getPlace(@Path("placeId") placeId: String): PlaceResponse =
        RaceUtils.getPlaceConfig(existingPlaceId(placeId)).toResponse()
}
