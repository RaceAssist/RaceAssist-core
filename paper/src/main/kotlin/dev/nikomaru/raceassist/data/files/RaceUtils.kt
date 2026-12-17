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

package dev.nikomaru.raceassist.data.files

import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.api.core.PlaceType
import dev.nikomaru.raceassist.data.plugin.PlaceConfig
import dev.nikomaru.raceassist.data.plugin.RaceConfig
import dev.nikomaru.raceassist.data.utils.json
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import dev.nikomaru.raceassist.data.value.IdentifiableRaceId
import dev.nikomaru.raceassist.games.race.RaceResultData
import dev.nikomaru.raceassist.utils.files.Config
import dev.nikomaru.raceassist.utils.Utils
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.http.content.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object RaceUtils : KoinComponent {
    private val plugin: RaceAssist by inject()

    // Race file writes are read-modify-writes; one lock per race keeps two of them from interleaving
    private val raceLocks = ConcurrentHashMap<String, Mutex>()

    private fun raceLock(raceId: IdentifiableRaceId) = raceLocks.computeIfAbsent(raceId.raceId) { Mutex() }

    private fun raceFile(raceId: IdentifiableRaceId) =
        plugin.dataFolder.resolve("RaceData").resolve("${raceId.raceId}.json")

    private fun placeFile(placeId: IdentifiablePlaceId) =
        plugin.dataFolder.resolve("PlaceData").resolve("${placeId.placeId}.json")

    fun existsRace(raceId: IdentifiableRaceId): Boolean = raceFile(raceId).exists()

    fun existsPlace(placeId: IdentifiablePlaceId): Boolean = placeFile(placeId).exists()

    /**
     * Changes a race file: under the race's lock it reads the file, applies [change] and atomically replaces the file.
     * Race files are written only here and in [createRaceConfig].
     * @param change returns the config to write, or null to write nothing
     */
    suspend fun updateRaceConfig(raceId: IdentifiableRaceId, change: (RaceConfig) -> RaceConfig?) {
        val file = raceFile(raceId)
        val text = raceLock(raceId).withLock {
            withContext(Dispatchers.IO) {
                // A save queued before a delete must not bring the race back
                if (!file.exists()) return@withContext null
                val updated = change(json.decodeFromString<RaceConfig>(file.readText())) ?: return@withContext null
                json.encodeToString(updated).also { file.writeAtomically(it) }
            }
        } ?: return
        postRecord("race/${raceId.raceId}", text)
    }

    /**
     * Writes the file of a new race.
     * @return false if a race with that id already exists
     */
    suspend fun createRaceConfig(config: RaceConfig): Boolean {
        val file = raceFile(config.raceId)
        val text = raceLock(config.raceId).withLock {
            withContext(Dispatchers.IO) {
                if (file.exists()) return@withContext null
                json.encodeToString(config).also { file.writeAtomically(it) }
            }
        } ?: return false
        postRecord("race/${config.raceId.raceId}", text)
        return true
    }

    /**
     * Deletes a race file under the race's lock, so no save in flight writes it again.
     */
    suspend fun deleteRaceConfig(raceId: IdentifiableRaceId) {
        raceLock(raceId).withLock {
            withContext(Dispatchers.IO) { raceFile(raceId).delete() }
        }
    }

    suspend fun PlaceConfig.PlainPlaceConfig.save() {
        val text = json.encodeToString(this)
        withContext(Dispatchers.IO) { placeFile(placeId).writeAtomically(text) }
        postRecord("place/${placeId.placeId}", text)
    }

    // A crash mid-write leaves the old file intact instead of half-written JSON
    private fun File.writeAtomically(text: String) {
        parentFile.mkdirs()
        // Not Files.createTempFile: its owner-only permissions would replace the file's
        val temp = toPath().resolveSibling("$name.${UUID.randomUUID()}.tmp")
        try {
            Files.writeString(temp, text)
            Files.move(temp, toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    // The file is already saved, so a failed POST is only logged
    private suspend fun postRecord(path: String, body: String) {
        Config.config.webAPI?.recordUrl?.forEach {
            try {
                Utils.client.post(it.url.trimEnd('/') + "/" + path) {
                    setBody(TextContent(body, ContentType.Application.Json))
                    basicAuth(it.name, it.password)
                }
            } catch (e: Exception) {
                plugin.logger.warning("Failed to post $path to ${it.url}: ${e.message}")
            }
        }
    }

    suspend fun getRaceConfig(raceId: IdentifiableRaceId) = withContext(Dispatchers.IO) {
        json.decodeFromString<RaceConfig>(raceFile(raceId).readText())
    }

    suspend fun getPlainPlaceConfig(placeId: IdentifiablePlaceId) = withContext(Dispatchers.IO) {
        json.decodeFromString<PlaceConfig.PlainPlaceConfig>(placeFile(placeId).readText())
    }

    suspend fun getPlaceConfig(placeId: IdentifiablePlaceId) = withContext(Dispatchers.IO) {
        json.decodeFromString<PlaceConfig>(placeFile(placeId).readText())
    }

    /**
     * Reads the result of the race's last finished run.
     * @return the result, or null if the race has not finished a run yet
     */
    suspend fun getRaceResult(raceId: IdentifiableRaceId) = withContext(Dispatchers.IO) {
        val file = plugin.dataFolder.resolve("result").resolve("${raceId.raceId}.json")
        if (!file.exists()) return@withContext null
        return@withContext json.decodeFromString<RaceResultData>(file.readText())
    }

    fun getPlaceType(placeId: IdentifiablePlaceId) = runBlocking(Dispatchers.IO) {
        val file = placeFile(placeId)
        if (!file.exists()) return@runBlocking null
        when (json.decodeFromString<PlaceConfig>(file.readText()).placeType) {
            PlaceType.PLAIN -> PlaceType.PLAIN
            PlaceType.PLANE_VECTOR -> PlaceType.PLANE_VECTOR
            else -> null
        }
    }
}
