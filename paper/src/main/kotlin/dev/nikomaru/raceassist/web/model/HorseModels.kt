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

import dev.nikomaru.raceassist.games.horse.data.HorseData
import kotlinx.serialization.Serializable
import org.bukkit.Bukkit

/**
 * A race the horse ran in.
 * @property raceId the race id
 * @property rank the finishing position
 */
@Serializable
data class HorseHistoryResponse(val raceId: String, val rank: Int)

/**
 * GET /horses/{horseId}: the horse as RaceAssist last recorded it.
 * @property uuid the horse's UUID
 * @property name the horse's custom name, if any
 * @property owner the owner, if tamed
 * @property breeder the player who bred the horse, if known
 * @property mother the mother's UUID, if known
 * @property father the father's UUID, if known
 * @property color the coat color
 * @property style the markings
 * @property speed the speed in blocks per second
 * @property jump the jump height in blocks
 * @property health the maximum health
 * @property birthDate when the horse was born (ISO 8601), if known
 * @property deathDate when the horse died (ISO 8601), if it has
 * @property recordedAt when this data was recorded (ISO 8601)
 * @property history the races the horse ran in
 */
@Serializable
data class HorseResponse(
    val uuid: String,
    val name: String?,
    val owner: PlayerResponse?,
    val breeder: PlayerResponse?,
    val mother: String?,
    val father: String?,
    val color: String,
    val style: String,
    val speed: Double,
    val jump: Double,
    val health: Double,
    val birthDate: String?,
    val deathDate: String?,
    val recordedAt: String,
    val history: List<HorseHistoryResponse>,
)

fun HorseData.toResponse(): HorseResponse = HorseResponse(
    uuid = horse.toString(),
    name = name,
    owner = owner?.let { PlayerResponse.of(Bukkit.getOfflinePlayer(it)) },
    breeder = breeder?.let { PlayerResponse.of(Bukkit.getOfflinePlayer(it)) },
    mother = mother?.toString(),
    father = father?.toString(),
    color = color,
    style = style,
    speed = speed,
    jump = jump,
    health = health,
    birthDate = birthDate?.toOffsetDateTime()?.toString(),
    deathDate = deathDate?.toOffsetDateTime()?.toString(),
    recordedAt = lastRecordDate.toOffsetDateTime().toString(),
    history = history.map { HorseHistoryResponse(it.raceId, it.rank) },
)
