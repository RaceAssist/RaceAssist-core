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
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.minimessage.translation.MiniMessageTranslationStore
import net.kyori.adventure.translation.GlobalTranslator
import net.kyori.adventure.translation.Translator
import java.io.File
import java.util.Locale
import java.util.Properties
import java.util.logging.Logger

/**
 * Registers the files in [directory] (`<locale>.properties`, MiniMessage with `<arg:n>` placeholders)
 * as a MiniMessage translation store in the [GlobalTranslator].
 *
 * The bundled locales are copied into [directory] on first run. Their bundled keys are the fallback
 * for keys missing from the copied file, so an old file still resolves keys added by an update.
 * Any other `<locale>.properties` an admin puts in [directory] is loaded as an extra locale.
 */
class TranslateManagerImpl(
    private val directory: File,
    private val logger: Logger,
) : TranslateManager {
    private var store: MiniMessageTranslationStore? = null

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
                val messages = translations.getOrPut(locale) { HashMap() }
                bundled(file.nameWithoutExtension)?.use { messages.putAll(read(it)) }
                file.inputStream().use { messages.putAll(read(it)) }
            }

        val newStore = MiniMessageTranslationStore.create(Key.key("raceassist", "translations"))
        newStore.defaultLocale(DEFAULT_LOCALE)
        translations.forEach { (locale, messages) -> newStore.registerAll(locale, messages) }
        GlobalTranslator.translator().addSource(newStore)
        store = newStore
    }

    override fun reload() {
        // Registering a key twice in one store throws, so the store is rebuilt rather than refilled
        unload()
        load()
    }

    override fun unload() {
        store?.let { GlobalTranslator.translator().removeSource(it) }
        store = null
    }

    private fun bundled(name: String) = TranslateManagerImpl::class.java.getResourceAsStream("/translation/$name.properties")

    private fun read(input: java.io.InputStream): Map<String, String> {
        val properties = Properties()
        properties.load(input.reader(Charsets.UTF_8))
        return properties.stringPropertyNames().associateWith { properties.getProperty(it) }
    }

    companion object {
        val DEFAULT_LOCALE: Locale = Locale.JAPAN
        private val BUNDLED_LOCALES = listOf("ja_JP", "en_US")
    }
}
