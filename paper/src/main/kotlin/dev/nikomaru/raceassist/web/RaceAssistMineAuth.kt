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

package dev.nikomaru.raceassist.web

import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.web.handler.BetApiHandler
import dev.nikomaru.raceassist.web.handler.HorseApiHandler
import dev.nikomaru.raceassist.web.handler.PlaceApiHandler
import dev.nikomaru.raceassist.web.handler.RaceApiHandler
import party.morino.mineauth.api.EndpointRegistrationException
import party.morino.mineauth.api.MineAuthApi

/**
 * Mounts the RaceAssist HTTP API on MineAuth's web server, under /api/v1/plugins/raceassist.
 *
 * MineAuth is optional. Only this object and the handlers refer to mineauth-api classes, and those classes exist only
 * when MineAuth is installed: check `server.pluginManager.getPlugin("MineAuth") != null` before calling [register], or
 * the JVM throws NoClassDefFoundError.
 */
object RaceAssistMineAuth {
    /** The URL namespace: the endpoints are mounted at /api/v1/plugins/raceassist */
    const val NAMESPACE: String = "raceassist"

    /**
     * Registers the endpoints. A failure is logged and leaves the rest of the plugin running.
     * @return the registration, to close when the plugin is disabled (typed as AutoCloseable so that callers do not
     *   refer to MineAuth types), or null when nothing was registered
     */
    fun register(plugin: RaceAssist): AutoCloseable? {
        // Null only in the short window where MineAuth is loaded but has not registered its service yet
        val api = MineAuthApi.get(plugin.server)
        if (api == null) {
            plugin.logger.warning("MineAuth is installed but its API is not available; the HTTP API is disabled")
            return null
        }
        return try {
            val registration = api.register(
                plugin,
                NAMESPACE,
                PlaceApiHandler(plugin.logger),
                RaceApiHandler(plugin.logger),
                BetApiHandler(),
                HorseApiHandler(),
            )
            plugin.logger.info("HTTP API mounted at ${registration.basePath}")
            registration.endpoints.forEach { plugin.logger.info("  ${it.httpMethod} ${it.fullPath}") }
            registration
        } catch (e: EndpointRegistrationException) {
            plugin.logger.severe("Failed to register the HTTP API with MineAuth: ${e.message}")
            null
        }
    }
}
