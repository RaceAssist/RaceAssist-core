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

package dev.nikomaru.raceassist.api.core.manager

/**
 * Loads RaceAssist's messages into the server's global translator, so that
 * `Component.translatable("raceassist.<key>")` renders in each receiver's locale.
 */
interface TranslateManager {
    /** Reads every translation file and registers the result with the global translator, replacing any earlier result. */
    fun load()

    /** Loads the files again. The registered translations stay until the new ones are ready. */
    fun reload()

    /** Removes the registered translations from the global translator. */
    fun unload()
}
