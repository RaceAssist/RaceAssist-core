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
package dev.nikomaru.raceassist.utils.files

import dev.nikomaru.raceassist.RaceAssist
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File

object Config : KoinComponent {
    val plugin: RaceAssist by inject()
    lateinit var config: ConfigData
    // Bump when ConfigData gains a field, so existing files are rewritten with its default
    private const val VERSION: String = "2.1.0"

    @ExperimentalSerializationApi
    fun load() {
        config = readConfig(plugin.dataFolder.resolve("config.json"))
    }

    @OptIn(ExperimentalSerializationApi::class)
    fun reload() {
        load()
    }

    @ExperimentalSerializationApi
    private fun readConfig(file: File): ConfigData {
        if (!file.exists()) {
            file.parentFile.mkdirs()
            val discordWebHook = DiscordWebHook(arrayListOf(), arrayListOf(), arrayListOf(), arrayListOf(), arrayListOf())
            val recordHorse = RecordHorse(13.5, 3.8)
            val webAPI = WebAPI(arrayListOf(), null)
            val configData = ConfigData(VERSION, 40, 200, discordWebHook, recordHorse, webAPI, 600000, null)
            file.writeText(json.encodeToString(configData))
            plugin.logger.info("Created ${file.name}")
            return configData
        }
        val configData = try {
            json.decodeFromString<ConfigData>(file.readText())
        } catch (e: Exception) {
            // Never replace a file the admin can still fix: it holds the MySQL, webhook and web API settings
            plugin.logger.severe("Could not read ${file.name}; fix or remove it: ${e.message}")
            throw e
        }
        if (configData.version == VERSION) return configData
        // Keep the admin's settings; fields added since then are written with their defaults
        return configData.copy(version = VERSION).also { file.writeText(json.encodeToString(it)) }
    }

}

@ExperimentalSerializationApi
private val json = Json {
    isLenient = true
    prettyPrint = true
    ignoreUnknownKeys = true
    // Write defaulted fields too, so admins can see and edit them
    encodeDefaults = true
}
