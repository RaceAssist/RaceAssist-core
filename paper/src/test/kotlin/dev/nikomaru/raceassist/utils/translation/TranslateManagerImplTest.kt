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

import net.kyori.adventure.text.ComponentLike
import net.kyori.adventure.text.minimessage.translation.Argument
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.Locale
import java.util.Properties
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger

class TranslateManagerImplTest {
    @TempDir
    lateinit var dataFolder: File

    private val directory by lazy { File(dataFolder, "translation") }
    private val warnings = mutableListOf<String>()
    private val logger = Logger.getAnonymousLogger().apply {
        useParentHandlers = false
        addHandler(object : Handler() {
            override fun publish(record: LogRecord) {
                if (record.level == Level.WARNING) warnings += record.message
            }

            override fun flush() {}

            override fun close() {}
        })
    }
    private var configuredLocale = "ja_JP"
    private val manager by lazy { TranslateManagerImpl(directory, logger) { configuredLocale } }

    @AfterEach
    fun tearDown() = manager.unload()

    private fun render(locale: Locale, key: String, vararg args: ComponentLike): String =
        PlainTextComponentSerializer.plainText().serialize(Translations.render(locale, key, *args))

    private fun bundled(name: String): Properties = Properties().apply {
        TranslateManagerImpl::class.java.getResourceAsStream("/translation/$name.properties")!!
            .use { load(it.reader(Charsets.UTF_8)) }
    }

    @Test
    fun copiesBundledFilesOnFirstLoad() {
        manager.load()
        assertTrue(File(directory, "ja_JP.properties").isFile)
        assertTrue(File(directory, "en_US.properties").isFile)
        assertEquals(emptyList<String>(), warnings)
    }

    @Test
    fun bundledFilesHaveTheSameKeysAndNamedPlaceholders() {
        val ja = bundled("ja_JP")
        val en = bundled("en_US")
        assertEquals(ja.stringPropertyNames(), en.stringPropertyNames())
        assertFalse((ja.values + en.values).any { "<arg:" in it.toString() })
    }

    @Test
    fun substitutesNamedArgumentsPerLocale() {
        manager.load()
        val args = arrayOf(Argument.string("player", "<b>Alex"), Argument.string("race_id", "derby"))
        // Argument.string inserts plain text: MiniMessage tags typed by a player are not parsed
        assertEquals("<b>Alex を derby に追加しました", render(Locale.JAPAN, "raceassist.command.player.add.success", *args))
        assertEquals("Added <b>Alex to derby.", render(Locale.US, "raceassist.command.player.add.success", *args))
        assertEquals(
            "Lap 1000 / 3",
            render(Locale.US, "raceassist.race.lap.current", Argument.numeric("lap", 1000), Argument.numeric("total", 3)),
        )
    }

    @Test
    fun escapedAngleBracketsShowAsText() {
        manager.load()
        val raceId = Argument.string("race_id", "derby-1")
        assertEquals(
            "To pay out manually, run /ra bet pay derby-1 <jockey>",
            render(Locale.US, "raceassist.race.payout.manual_hint", raceId),
        )
        assertEquals(
            "手動で払い戻す場合は /ra bet pay derby-1 <騎手> を実行してください",
            render(Locale.JAPAN, "raceassist.race.payout.manual_hint", raceId),
        )
    }

    @Test
    fun unknownLocaleFallsBackToTheConfiguredDefault() {
        configuredLocale = "en_US"
        manager.load()
        assertEquals(Locale.US, manager.defaultLocale)
        assertEquals("You joined the audience.", render(Locale.GERMANY, "raceassist.command.audience.join.success"))
    }

    @Test
    fun defaultLocaleWithoutTranslationsWarnsAndFallsBackToJapanese() {
        configuredLocale = "de_DE"
        manager.load()
        assertEquals(Locale.JAPAN, manager.defaultLocale)
        assertTrue(warnings.any { "de_DE" in it }, warnings.toString())
        assertEquals("参加しました", render(Locale.GERMANY, "raceassist.command.audience.join.success"))
    }

    @Test
    fun loadsAdminLocaleFilesAndFallsBackToBundledKeys() {
        directory.mkdirs()
        File(directory, "ko_KR.properties").writeText("raceassist.command.audience.join.success=참가했습니다\n", Charsets.UTF_8)
        // A file copied by an older version lacks newer keys; the bundled ones fill the gap
        File(directory, "en_US.properties").writeText("raceassist.command.audience.join.success=In!\n", Charsets.UTF_8)
        manager.load()
        assertEquals("참가했습니다", render(Locale.KOREA, "raceassist.command.audience.join.success"))
        assertEquals("In!", render(Locale.US, "raceassist.command.audience.join.success"))
        assertEquals("You left the audience.", render(Locale.US, "raceassist.command.audience.leave.success"))
        assertEquals(emptyList<String>(), warnings)
    }

    @Test
    fun warnsAboutFilesFromOlderVersionsWithoutRewritingThem() {
        directory.mkdirs()
        val old = "raceassist.player-join=<color:green><arg:0>has joined.\n"
        val file = File(directory, "en_US.properties").apply { writeText(old, Charsets.UTF_8) }
        manager.load()
        assertTrue(warnings.any { "en_US.properties" in it && "<arg:N>" in it }, warnings.toString())
        assertTrue(warnings.any { "en_US.properties" in it && "raceassist.player-join" in it }, warnings.toString())
        assertFalse(warnings.any { "ja_JP.properties" in it }, warnings.toString())
        assertEquals(old, file.readText(Charsets.UTF_8))
        // The bundled text still shows for the renamed key
        assertEquals("Alex joined.", render(Locale.US, "raceassist.race.jockey_joined", Argument.string("player", "Alex")))
    }

    @Test
    fun malformedFileIsSkippedWithAWarning() {
        manager.load()
        // "\users" is a malformed \uXXXX escape, so Properties.load throws
        File(directory, "en_US.properties").writeText("raceassist.command.audience.join.success=C:\\users\n", Charsets.UTF_8)
        File(directory, "ko_KR.properties").writeText("raceassist.command.audience.join.success=C:\\users\n", Charsets.UTF_8)
        // The other files still load, so this edit shows after the reload
        File(directory, "ja_JP.properties").writeText("raceassist.command.audience.join.success=入場しました\n", Charsets.UTF_8)
        configuredLocale = "ko_KR"
        assertDoesNotThrow { manager.reload() }
        assertTrue(warnings.any { "en_US.properties" in it }, warnings.toString())
        assertTrue(warnings.any { "ko_KR.properties" in it }, warnings.toString())
        // The bundled text replaces the unreadable bundled locale, and the unreadable added locale is not registered
        assertEquals("You joined the audience.", render(Locale.US, "raceassist.command.audience.join.success"))
        assertEquals("入場しました", render(Locale.JAPAN, "raceassist.command.audience.join.success"))
        assertEquals(Locale.JAPAN, manager.defaultLocale)
    }

    @Test
    fun reloadRebuildsTheStore() {
        manager.load()
        assertDoesNotThrow {
            manager.reload()
            manager.reload()
        }
        assertEquals("参加しました", render(Locale.JAPAN, "raceassist.command.audience.join.success"))
    }
}
