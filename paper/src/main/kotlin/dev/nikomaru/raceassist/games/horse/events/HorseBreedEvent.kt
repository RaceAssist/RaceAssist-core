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

package dev.nikomaru.raceassist.games.horse.events

import dev.nikomaru.raceassist.RaceAssist
import dev.nikomaru.raceassist.data.utils.json
import dev.nikomaru.raceassist.utils.files.Config
import dev.nikomaru.raceassist.games.horse.data.HorseData
import dev.nikomaru.raceassist.games.horse.utlis.HorseUtils.getCalcJump
import dev.nikomaru.raceassist.games.horse.utlis.HorseUtils.getCalcMaxHealth
import dev.nikomaru.raceassist.games.horse.utlis.HorseUtils.getCalcSpeed
import dev.nikomaru.raceassist.games.horse.utlis.HorseUtils.saveData
import dev.nikomaru.raceassist.utils.Utils
import dev.nikomaru.raceassist.utils.Utils.toPlainText
import dev.nikomaru.raceassist.utils.translation.Translations.sendTranslated
import dev.nikomaru.raceassist.utils.translation.Translations.translate
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import net.kyori.adventure.key.Key
import net.kyori.adventure.sound.Sound
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.minimessage.translation.Argument
import org.bukkit.entity.EntityType
import org.bukkit.entity.Horse
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityBreedEvent
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.ZonedDateTime
import java.util.*

class HorseBreedEvent : Listener, KoinComponent {
    val plugin: RaceAssist by inject()

    @EventHandler
    suspend fun onHorseBreed(event: EntityBreedEvent) {
        if (event.entity.type != EntityType.HORSE) {
            return
        }
        val horse = event.entity as Horse

        if (horse.getCalcSpeed() < Config.config.recordHorse.minSpeed && horse.getCalcJump() < Config.config.recordHorse.minJump) {
            return
        }
        val mother = event.mother as Horse
        val father = event.father as Horse

        mother.saveData()
        father.saveData()

        val data = HorseData(
            horse.uniqueId,
            event.breeder?.uniqueId,
            null,
            mother.uniqueId,
            father.uniqueId,
            arrayListOf(),
            horse.color.name,
            horse.style.name,
            horse.getCalcSpeed(),
            horse.getCalcJump(),
            horse.getCalcMaxHealth(),
            horse.customName()?.toPlainText(),
            ZonedDateTime.now(),
            ZonedDateTime.now(),
            null
        )

        if (!plugin.dataFolder.resolve("horse").exists()) {
            plugin.dataFolder.resolve("horse").mkdirs()
        }

        val file = plugin.dataFolder.resolve("horse").resolve("${horse.uniqueId}.json")
        val dataString = json.encodeToString(data)

        withContext(Dispatchers.IO) { file.writeText(dataString) }


        withContext(Dispatchers.IO) {
            Config.config.webAPI?.recordUrl?.forEach {
                var editUrl = it.url
                if (editUrl.last() != '/') {
                    editUrl += "/"
                }
                editUrl += "v1/horse/push/${horse.uniqueId}"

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

        val breeder = event.breeder ?: return
        val url = Config.config.webAPI?.webPage?.run {
            if (this.last() == '/') this + "horse/${horse.uniqueId}" else this + "/horse/${horse.uniqueId}"
        }
        // The link is left out when no web page is configured: a click event needs a real URL
        val link = url?.let { breeder.translate("raceassist.horse.breed.link").clickEvent(ClickEvent.openUrl(it)) }
            ?: Component.empty()
        breeder.sendTranslated(
            "raceassist.horse.breed.recorded",
            Argument.string("uuid", horse.uniqueId.toString()),
            Argument.component("link", link)
        )
        breeder.playSound(Sound.sound(Key.key("block.note_block.bell"), Sound.Source.BLOCK, 1f, 1f))
    }

}

