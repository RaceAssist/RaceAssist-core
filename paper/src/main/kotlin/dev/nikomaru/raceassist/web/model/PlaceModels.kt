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

import dev.nikomaru.raceassist.data.plugin.PlaceConfig
import kotlinx.serialization.Serializable

/**
 * A place in a list.
 * @property id the place id
 * @property type how races on the place are judged (PLAIN or PLANE_VECTOR)
 * @property name the display name, if set
 */
@Serializable
data class PlaceSummaryResponse(val id: String, val type: String, val name: String?)

/** GET /places */
@Serializable
data class PlaceListResponse(val places: List<PlaceSummaryResponse>)

/**
 * GET /places/{placeId}. The track geometry and the rendered track image stay in game.
 * @property id the place id
 * @property type how races on the place are judged (PLAIN or PLANE_VECTOR)
 * @property name the display name, if set
 * @property imageUrl the image URL, if set
 * @property owner the place's owner
 * @property staff the players who may edit the place
 */
@Serializable
data class PlaceResponse(
    val id: String,
    val type: String,
    val name: String?,
    val imageUrl: String?,
    val owner: PlayerResponse,
    val staff: List<PlayerResponse>,
)

fun PlaceConfig.toSummary(): PlaceSummaryResponse = PlaceSummaryResponse(placeId.placeId, placeType.name, placeName)

fun PlaceConfig.toResponse(): PlaceResponse = PlaceResponse(
    id = placeId.placeId,
    type = placeType.name,
    name = placeName,
    imageUrl = placeImageUrl,
    owner = PlayerResponse.of(owner),
    staff = staff.map(PlayerResponse::of),
)
