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

import dev.nikomaru.raceassist.games.horse.utlis.HorseUtils
import dev.nikomaru.raceassist.web.model.HorseResponse
import dev.nikomaru.raceassist.web.model.toResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import party.morino.mineauth.api.annotations.Get
import party.morino.mineauth.api.annotations.Path
import party.morino.mineauth.api.annotations.Public
import party.morino.mineauth.api.http.HttpError
import party.morino.mineauth.api.http.HttpStatus
import java.util.*

/**
 * Horses RaceAssist has recorded (tamed or bred horses that meet the recording threshold).
 *
 * Refers to mineauth-api classes, so create it only after checking that MineAuth is installed.
 */
class HorseApiHandler {

    /**
     * GET /horses/{horseId}: the recorded data, which also covers horses in unloaded chunks.
     * @throws HttpError 404 when the horse was never recorded
     */
    @Get("/horses/{horseId}")
    @Public(reason = "Horse stats and pedigree were public in the previous web API")
    suspend fun getHorse(@Path("horseId") horseId: UUID): HorseResponse =
        withContext(Dispatchers.IO) { HorseUtils.getRecordedData(horseId) }?.toResponse()
            ?: throw httpError(HttpStatus.NOT_FOUND, "Horse not found: $horseId", "horse_not_found")
}
