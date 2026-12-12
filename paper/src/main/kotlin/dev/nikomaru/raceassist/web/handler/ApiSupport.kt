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

import dev.nikomaru.raceassist.data.files.RaceUtils
import dev.nikomaru.raceassist.data.value.PlaceId
import dev.nikomaru.raceassist.data.value.RaceId
import party.morino.mineauth.api.http.HttpError
import party.morino.mineauth.api.http.HttpStatus
import java.io.IOException
import java.util.logging.Logger

/** The permission nodes the HTTP API checks: the nodes of the in-game commands that do the same thing. */
object ApiPermissions {
    /** Place bets, like `/ra bet open` */
    const val PLACE_BETS = "raceassist.commands.bet.open"

    /** List every bet on a race, like `/ra bet list` */
    const val LIST_RACE_BETS = "raceassist.commands.bet.list"
}

/**
 * Creates an [HttpError] for a handler to throw.
 *
 * Every constructor argument is passed on purpose. Leaving one to its default makes Kotlin call a synthetic
 * constructor whose signature names kotlin.jvm.internal.DefaultConstructorMarker; RaceAssist and MineAuth each load
 * their own Kotlin runtime, so the JVM sees two different classes of that name and throws a LinkageError (loader
 * constraint violation). The same applies to every other mineauth-api call with default arguments.
 */
internal fun httpError(status: HttpStatus, message: String, code: String): HttpError =
    HttpError(status, message, code, emptyMap())

/**
 * Turns a path segment into the id of an existing race.
 * @throws HttpError 404 when no such race exists
 */
internal fun existingRaceId(id: String): RaceId =
    RaceId(id).takeIf { isFileName(id) && RaceUtils.existsRace(it) } ?: throw raceNotFound(id)

/**
 * Turns a path segment into the id of an existing place.
 * @throws HttpError 404 when no such place exists
 */
internal fun existingPlaceId(id: String): PlaceId =
    PlaceId(id).takeIf { isFileName(id) && RaceUtils.existsPlace(it) }
        ?: throw httpError(HttpStatus.NOT_FOUND, "Place not found: $id", "place_not_found")

internal fun raceNotFound(id: String): HttpError =
    httpError(HttpStatus.NOT_FOUND, "Race not found: $id", "race_not_found")

// Ids name files ("<id>.json"), so an id that is a single path component cannot reach outside the data folder
private fun isFileName(id: String): Boolean = id.isNotBlank() && '/' !in id && '\\' !in id

/**
 * Reads one entry of a list, leaving it out when its data file cannot be read, so that one broken file does not
 * fail the whole list.
 * @return the entry, or null when the file is broken (the error is logged)
 */
internal inline fun <T> readOrSkip(logger: Logger, kind: String, id: String, read: () -> T): T? = try {
    read()
} catch (e: IOException) {
    logger.warning("Leaving $kind $id out of the HTTP API: ${e.message}")
    null
} catch (e: IllegalArgumentException) {
    // kotlinx-serialization errors are IllegalArgumentExceptions
    logger.warning("Leaving $kind $id out of the HTTP API: ${e.message}")
    null
}
