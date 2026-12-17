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

package dev.nikomaru.raceassist.commands.parser

import dev.nikomaru.raceassist.commands.utils.CommandSuggestions
import dev.nikomaru.raceassist.data.value.IdentifiablePlaceId
import dev.nikomaru.raceassist.data.value.OperateRaceId
import dev.nikomaru.raceassist.data.value.PlaceId
import dev.nikomaru.raceassist.data.value.RaceId
import org.bukkit.command.CommandSender
import org.incendo.cloud.CommandManager
import org.incendo.cloud.context.CommandContext
import org.incendo.cloud.context.CommandInput
import org.incendo.cloud.parser.ArgumentParseResult
import org.incendo.cloud.parser.ArgumentParser
import org.incendo.cloud.parser.ParserDescriptor
import org.incendo.cloud.suggestion.BlockingSuggestionProvider
import org.incendo.cloud.suggestion.Suggestion

/**
 * Reads one word as a race or place id.
 *
 * It does not check that the id exists or that the sender may operate it: `place create` and
 * `setting create` take ids that do not exist yet, and every command already checks both.
 */
class IdParser<T : Any>(
    private val wrap: (String) -> T,
    private val suggest: (CommandSender) -> List<Suggestion>,
) : ArgumentParser<CommandSender, T>, BlockingSuggestionProvider<CommandSender> {

    override fun parse(
        commandContext: CommandContext<CommandSender>,
        commandInput: CommandInput
    ): ArgumentParseResult<T> = ArgumentParseResult.success(wrap(commandInput.readString()))

    override fun suggestions(
        commandContext: CommandContext<CommandSender>,
        input: CommandInput
    ): Iterable<Suggestion> = suggest(commandContext.sender())

    companion object {
        /** Registers a parser for every id type used as a command parameter. Call before parsing commands. */
        fun register(manager: CommandManager<CommandSender>) {
            val registry = manager.parserRegistry()
            registry.registerParser(
                ParserDescriptor.of(IdParser(::RaceId) { CommandSuggestions.races(it) }, RaceId::class.java)
            )
            registry.registerParser(
                ParserDescriptor.of(
                    IdParser(::OperateRaceId) { CommandSuggestions.races(it, operableOnly = true) },
                    OperateRaceId::class.java
                )
            )
            registry.registerParser(
                ParserDescriptor.of(IdParser(::PlaceId) { CommandSuggestions.places(it) }, PlaceId::class.java)
            )
            registry.registerParser(
                ParserDescriptor.of(
                    IdParser<IdentifiablePlaceId>(::PlaceId) { CommandSuggestions.places(it) },
                    IdentifiablePlaceId::class.java
                )
            )
        }
    }
}
