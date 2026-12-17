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
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.ComponentLike
import net.kyori.adventure.translation.GlobalTranslator
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.koin.core.context.GlobalContext
import java.util.Locale

/**
 * Renders translation keys into components in an explicit locale.
 *
 * Messages use named MiniMessage placeholders such as `<player>`. Pass their values with
 * [net.kyori.adventure.text.minimessage.translation.Argument]:
 * - text a player typed or controls (names, ids, replacements): `Argument.string("player", name)`,
 *   which is inserted as plain text and never parsed as MiniMessage
 * - numbers: `Argument.numeric("rank", rank)`
 * - a component built elsewhere: `Argument.component("name", component)`
 */
object Translations {
    /** Locale used before translations are loaded, and when the configured one has no translation file. */
    val BUILTIN_DEFAULT_LOCALE: Locale = Locale.JAPAN

    /** The `translation.defaultLocale` of config.json, used for the console and the Discord webhook. */
    fun defaultLocale(): Locale =
        (GlobalContext.getOrNull()?.getOrNull<TranslateManager>() as? TranslateManagerImpl)?.defaultLocale
            ?: BUILTIN_DEFAULT_LOCALE

    /**
     * Renders [key] in [locale]. A locale without a translation falls back to [defaultLocale].
     *
     * @param args the placeholder values, made with `Argument`
     */
    fun render(locale: Locale, key: String, vararg args: ComponentLike): Component =
        GlobalTranslator.render(Component.translatable(key, *args), locale)

    /** The locale messages to this sender are rendered in: the client language of a player, else [defaultLocale]. */
    fun CommandSender.messageLocale(): Locale = (this as? Player)?.locale() ?: defaultLocale()

    /** Renders [key] in this sender's locale, for titles, action bars, scoreboards and item names. */
    fun CommandSender.translate(key: String, vararg args: ComponentLike): Component =
        render(messageLocale(), key, *args)

    /** Sends [key] rendered in this sender's locale as a chat message. */
    fun CommandSender.sendTranslated(key: String, vararg args: ComponentLike) {
        sendMessage(translate(key, *args))
    }
}
