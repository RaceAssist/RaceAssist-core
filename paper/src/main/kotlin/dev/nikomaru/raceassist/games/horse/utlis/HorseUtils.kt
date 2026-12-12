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

package dev.nikomaru.raceassist.games.horse.utlis

import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.data.utils.json
import dev.nikomaru.raceassist.utils.files.Config
import dev.nikomaru.raceassist.games.horse.data.HorseData
import dev.nikomaru.raceassist.utils.Utils
import dev.nikomaru.raceassist.utils.Utils.toPlainText
import dev.nikomaru.raceassist.utils.coroutines.async
import dev.nikomaru.raceassist.games.horse.data.History
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Horse
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.ZonedDateTime
import java.util.*
import kotlin.math.pow

object HorseUtils : KoinComponent {
    val plugin: RaceAssist by inject()

    fun Horse.getCalcSpeed(): Double {
        return this.getAttribute(Attribute.MOVEMENT_SPEED)!!.value * 42.162962963
    }

    fun Horse.getCalcJump(): Double {
        return this.jumpStrength.pow(1.7) * 5.293
    }

    fun Horse.getCalcMaxHealth(): Double {
        return this.getAttribute(Attribute.MAX_HEALTH)!!.value
    }

    /**
     * Reads the data recorded for a horse, which exists for loaded and unloaded horses alike.
     * @param uuid the horse's UUID
     * @return the recorded data, or null if the horse was never recorded
     */
    fun getRecordedData(uuid: UUID): HorseData? {
        val file = plugin.dataFolder.resolve("horse").resolve("$uuid.json")
        if (!file.exists()) {
            return null
        }
        return json.decodeFromString<HorseData>(file.readText())
    }

    fun Horse.getMotherUniqueId(): UUID? {
        val uuid = this.uniqueId
        val file = plugin.dataFolder.resolve("horse").resolve("$uuid.json")
        if (!file.exists()) {
            return null
        }
        val data = json.decodeFromString<HorseData>(file.readText())
        return data.mother
    }

    fun Horse.getFatherUniqueId(): UUID? {
        val uuid = this.uniqueId
        val file = plugin.dataFolder.resolve("horse").resolve("$uuid.json")
        if (!file.exists()) {
            return null
        }
        val data = json.decodeFromString<HorseData>(file.readText())
        return data.father
    }

    fun Horse.getBreaderUniqueId(): UUID? {
        val uuid = this.uniqueId
        val file = plugin.dataFolder.resolve("horse").resolve("$uuid.json")
        if (!file.exists()) {
            return null
        }
        val data = json.decodeFromString<HorseData>(file.readText())
        return data.breeder
    }

    fun Horse.getHistories(): ArrayList<History> {
        val uuid = this.uniqueId
        val file = plugin.dataFolder.resolve("horse").resolve("$uuid.json")
        if (!file.exists()) {
            return arrayListOf()
        }
        val data = json.decodeFromString<HorseData>(file.readText())
        return data.history
    }

    fun Horse.getBirthDate(): ZonedDateTime? {
        val uuid = this.uniqueId
        val file = plugin.dataFolder.resolve("horse").resolve("$uuid.json")
        if (!file.exists()) {
            return null
        }
        val data = json.decodeFromString<HorseData>(file.readText())
        return data.birthDate
    }

    fun Horse.getDeathDate(): ZonedDateTime? {
        val uuid = this.uniqueId
        val file = plugin.dataFolder.resolve("horse").resolve("$uuid.json")
        if (!file.exists()) {
            return null
        }
        val data = json.decodeFromString<HorseData>(file.readText())
        return data.deathDate
    }

    fun Horse.isMatchStatus(): Boolean {
        return !(this.getCalcSpeed() < Config.config.recordHorse.minSpeed && this.getCalcJump() < Config.config.recordHorse.minJump)
    }

    suspend fun Horse.saveData() {
        val uuid = this.uniqueId

        val file = plugin.dataFolder.resolve("horse").resolve("$uuid.json")
        lateinit var data: HorseData

        if (file.exists()) {
            val beforeData = json.decodeFromString<HorseData>(file.readText())
            data = beforeData.copy(
                owner = this.owner?.uniqueId,
                name = this.customName()?.toPlainText(),
                lastRecordDate = ZonedDateTime.now(),
            )
        } else {
            data = HorseData(
                this.uniqueId,
                null,
                this.ownerUniqueId,
                null,
                null,
                arrayListOf(),
                this.color.name,
                this.style.name,
                this.getCalcSpeed(),
                this.getCalcJump(),
                this.getCalcMaxHealth(),
                this.customName()?.toPlainText(),
                null,
                ZonedDateTime.now(),
                null
            )
        }
        val dataString = json.encodeToString(data)
        withContext(Dispatchers.async) {
            file.writeText(dataString)
        }

        withContext(Dispatchers.IO) {
            Config.config.webAPI?.recordUrl?.forEach {
                var editUrl = it.url
                if (editUrl.last() != '/') {
                    editUrl += "/"
                }
                editUrl += "v1/horse/push/$uuid"

                Utils.client.post(editUrl) {
                    contentType(ContentType.Application.Json)
                    setBody(data)
                    headers {
                        val token = Base64.getEncoder().encodeToString("${it.name}:${it.password}".toByteArray())
                        append("Authorization", "Basic $token")
                    }
                }
            }
        }
    }

    suspend fun updateKilledHorse(horse: Horse) {
        val uuid = horse.uniqueId
        val file = plugin.dataFolder.resolve("horse").resolve("${uuid}.json")

        if (!file.exists()) {
            return
        }

        val beforeData = json.decodeFromString<HorseData>(file.readText())
        val afterData = beforeData.copy(deathDate = ZonedDateTime.now())

        withContext(Dispatchers.IO) {
            val dataString = json.encodeToString(afterData)
            file.writeText(dataString)
            Config.config.webAPI?.recordUrl?.forEach {
                var editUrl = it.url
                if (editUrl.last() != '/') {
                    editUrl += "/"
                }
                editUrl += "v1/horse/push/${horse.uniqueId}"


                Utils.client.post(editUrl) {
                    contentType(ContentType.Application.Json)
                    setBody(afterData)
                    headers {
                        val token = Base64.getEncoder().encodeToString("${it.name}:${it.password}".toByteArray())
                        append("Authorization", "Basic $token")
                    }
                }
            }
        }

        return

    }
}