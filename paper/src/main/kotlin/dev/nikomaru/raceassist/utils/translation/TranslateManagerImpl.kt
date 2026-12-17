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

import dev.nikomaru.raceassist.api.core.manager.TranslateManager
import dev.nikomaru.raceassist.utils.files.Config
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.minimessage.translation.MiniMessageTranslationStore
import net.kyori.adventure.translation.GlobalTranslator
import net.kyori.adventure.translation.Translator
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import java.util.Properties
import java.util.logging.Logger

/**
 * Registers the files in [directory] (`<locale>.properties`, MiniMessage with named placeholders such as `<player>`)
 * as a MiniMessage translation store in the [GlobalTranslator]. [Translations] renders through it.
 *
 * The bundled locales are copied into [directory] on first run. Their bundled keys are the fallback
 * for keys missing from the copied file, so an old file still resolves keys added by an update.
 * Any other `<locale>.properties` an admin puts in [directory] is loaded as an extra locale.
 *
 * @param configuredDefaultLocale `translation.defaultLocale` of config.json, read on every load
 */
class TranslateManagerImpl(
    private val directory: File,
    private val logger: Logger,
    private val configuredDefaultLocale: () -> String = { Config.config.translation.defaultLocale },
) : TranslateManager {
    private var store: MiniMessageTranslationStore? = null

    /** Locale for the console, the Discord webhook and players whose language has no translation. */
    @Volatile
    var defaultLocale: Locale = Translations.BUILTIN_DEFAULT_LOCALE
        private set

    override fun load() {
        directory.mkdirs()
        BUNDLED_LOCALES.forEach { name ->
            val file = File(directory, "$name.properties")
            if (!file.exists()) {
                bundled(name)?.use { input -> file.outputStream().use { input.copyTo(it) } }
            }
        }
        val legacyDirectory = File(directory.parentFile, "lang")
        // Older versions always created this folder, so only warn when it holds files someone may have edited
        if (legacyDirectory.listFiles()?.isNotEmpty() == true) {
            logger.warning("${legacyDirectory.path} is no longer read; translations now live in ${directory.path}")
        }

        // Both bundled files have the same keys
        val knownKeys = bundled(BUNDLED_LOCALES.first())?.use { read(it).keys }.orEmpty()
        val translations = LinkedHashMap<Locale, MutableMap<String, String>>()
        directory.listFiles { file -> file.isFile && file.extension == "properties" }
            ?.sortedBy { it.name }
            ?.forEach { file ->
                val locale = Translator.parseLocale(file.nameWithoutExtension)
                if (locale == null) {
                    logger.warning("Skipping ${file.name}: the file name is not a locale")
                    return@forEach
                }
                logger.info("Loading translation ${file.name}")
                val bundledMessages = bundled(file.nameWithoutExtension)?.use { read(it) }
                val fileMessages = readFile(file)
                // An unreadable file of an added locale leaves nothing to show, so that locale is not registered
                if (fileMessages == null && bundledMessages == null) return@forEach
                val messages = translations.getOrPut(locale) { HashMap() }
                bundledMessages?.let { messages.putAll(it) }
                if (fileMessages != null) {
                    warnOutdated(file, fileMessages, knownKeys, bundledMessages != null)
                    messages.putAll(fileMessages)
                }
            }

        defaultLocale = resolveDefaultLocale(translations.keys)
        val newStore = MiniMessageTranslationStore.create(Key.key("raceassist", "translations"))
        newStore.defaultLocale(defaultLocale)
        translations.forEach { (locale, messages) -> newStore.registerAll(locale, messages) }
        // The old store is replaced only once the new one is built, so a failed reload keeps the current messages
        unload()
        GlobalTranslator.translator().addSource(newStore)
        store = newStore
    }

    override fun reload() {
        // Registering a key twice in one store throws, so load() builds a new store rather than refilling this one
        load()
    }

    override fun unload() {
        store?.let { GlobalTranslator.translator().removeSource(it) }
        store = null
    }

    /**
     * Warns about a file written for an older version: its keys or placeholders no longer match the code,
     * so those messages show the bundled text (or the raw placeholder). The file itself is left alone.
     */
    private fun warnOutdated(file: File, messages: Map<String, String>, knownKeys: Set<String>, isBundled: Boolean) {
        if (messages.values.any { "<arg:" in it }) {
            logger.warning("${file.path} uses the old <arg:N> placeholders; messages now use named ones such as <player>")
        }
        val unknownKeys = messages.keys - knownKeys
        if (unknownKeys.isNotEmpty()) {
            val fix = if (isBundled) {
                "Delete it to get the current file on the next load, then copy your edits back"
            } else {
                "Rename them as in ${BUNDLED_LOCALES.first()}.properties"
            }
            logger.warning(
                "${file.path} has ${unknownKeys.size} keys RaceAssist no longer uses, so they are ignored " +
                    "(for example ${unknownKeys.min()}). $fix"
            )
        }
    }

    /** The configured default locale, or [Translations.BUILTIN_DEFAULT_LOCALE] when it has no translation file. */
    private fun resolveDefaultLocale(available: Set<Locale>): Locale {
        val configured = configuredDefaultLocale()
        val locale = Translator.parseLocale(configured)
        if (locale != null && locale in available) return locale
        logger.warning(
            "translation.defaultLocale \"$configured\" has no file in ${directory.path}, " +
                "so ${Translations.BUILTIN_DEFAULT_LOCALE} is used"
        )
        return Translations.BUILTIN_DEFAULT_LOCALE
    }

    private fun bundled(name: String) = TranslateManagerImpl::class.java.getResourceAsStream("/translation/$name.properties")

    /** Reads a file in [directory], or returns null with a warning when it cannot be read or parsed. */
    private fun readFile(file: File): Map<String, String>? = try {
        file.inputStream().use { read(it) }
    } catch (e: IOException) {
        logger.warning("Failed to read ${file.path}, so it is ignored: ${e.message}")
        null
    } catch (e: IllegalArgumentException) {
        // A malformed \uXXXX escape, for example a Windows path such as C:\users
        logger.warning("Failed to read ${file.path}, so it is ignored: ${e.message}")
        null
    }

    private fun read(input: InputStream): Map<String, String> {
        val properties = Properties()
        properties.load(input.reader(Charsets.UTF_8))
        return properties.stringPropertyNames().associateWith { properties.getProperty(it) }
    }

    private companion object {
        val BUNDLED_LOCALES = listOf("ja_JP", "en_US")
    }
}
