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

import kotlinx.serialization.Serializable

@Serializable
data class ConfigData(
    val version: String,
    val threshold: Int,
    val delay: Long,
    val discordWebHook: DiscordWebHook,
    val recordHorse: RecordHorse,
    val webAPI: WebAPI?,
    val raceLimitMilliSecond: Long,
    val mySQL: MySQL?,
    // Defaulted so a config.json written before this field existed still loads
    val translation: TranslationConfig = TranslationConfig(),
)

/**
 * @property defaultLocale locale (such as `ja_JP`) used for the console, the Discord webhook and players
 * whose client language has no translation
 */
@Serializable
data class TranslationConfig(val defaultLocale: String = "ja_JP")

@Serializable
data class DiscordWebHook(
    val race: ArrayList<String>,
    val bet: ArrayList<String>,
    val place: ArrayList<String>,
    val horse: ArrayList<String>,
    val web: ArrayList<String>
)

@Serializable
data class RecordHorse(val minSpeed: Double, val minJump: Double)


@Serializable
data class WebAPI(
    val recordUrl: ArrayList<RecordLog>,
    val webPage: String? = null
)

@Serializable
data class RecordLog(val url: String, val name: String, val password: String)

@Serializable
data class MySQL(val url: String, val username: String, val password: String)