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

package dev.nikomaru.raceassist.utils.translation

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import net.kyori.adventure.translation.GlobalTranslator
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.Locale
import java.util.logging.Logger

class TranslateManagerImplTest {
    @TempDir
    lateinit var dataFolder: File

    private val manager by lazy { TranslateManagerImpl(File(dataFolder, "translation"), Logger.getLogger("test")) }

    @AfterEach
    fun tearDown() = manager.unload()

    private fun render(component: Component, locale: Locale): String =
        PlainTextComponentSerializer.plainText().serialize(GlobalTranslator.render(component, locale))

    @Test
    fun copiesBundledFilesOnFirstLoad() {
        manager.load()
        assertTrue(File(dataFolder, "translation/ja_JP.properties").isFile)
        assertTrue(File(dataFolder, "translation/en_US.properties").isFile)
    }

    @Test
    fun substitutesArgumentsPerLocale() {
        manager.load()
        val message = Component.translatable("raceassist.place-created", Component.text("<b>Tokyo"))
        // Arguments are inserted as components: MiniMessage tags in them are not parsed
        assertEquals("<b>Tokyoを作成しました", render(message, Locale.JAPAN))
        assertEquals("Created <b>Tokyo", render(message, Locale.US))
        assertEquals(
            "Cannot set other people's races.",
            render(Component.translatable("raceassist.only-race-creator-can-setting"), Locale.US),
        )
    }

    @Test
    fun unknownLocaleFallsBackToJapanese() {
        manager.load()
        assertEquals("参加しました", render(Component.translatable("raceassist.joined-group"), Locale.GERMANY))
    }

    @Test
    fun loadsAdminLocaleFilesAndFallsBackToBundledKeys() {
        val directory = File(dataFolder, "translation").apply { mkdirs() }
        File(directory, "ko_KR.properties").writeText("raceassist.joined-group=참가했습니다\n", Charsets.UTF_8)
        // A file left from an older version lacks newer keys; the bundled ones fill the gap
        File(directory, "en_US.properties").writeText("raceassist.joined-group=In!\n", Charsets.UTF_8)
        manager.load()
        assertEquals("참가했습니다", render(Component.translatable("raceassist.joined-group"), Locale.KOREA))
        assertEquals("In!", render(Component.translatable("raceassist.joined-group"), Locale.US))
        assertEquals("You have exited", render(Component.translatable("raceassist.to-exit-the-group"), Locale.US))
    }

    @Test
    fun reloadRebuildsTheStore() {
        manager.load()
        assertDoesNotThrow {
            manager.reload()
            manager.reload()
        }
        assertEquals("参加しました", render(Component.translatable("raceassist.joined-group"), Locale.JAPAN))
    }
}
