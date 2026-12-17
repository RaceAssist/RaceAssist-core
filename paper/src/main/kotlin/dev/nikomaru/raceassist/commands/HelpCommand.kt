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

package dev.nikomaru.raceassist.commands

import dev.nikomaru.raceassist.utils.translation.Translations.translate
import net.kyori.adventure.text.minimessage.translation.Argument as MessageArgument
import org.bukkit.command.CommandSender
import org.incendo.cloud.CommandManager
import org.incendo.cloud.annotation.specifier.Greedy
import org.incendo.cloud.annotations.AnnotationParser
import org.incendo.cloud.annotations.Argument
import org.incendo.cloud.annotations.Command
import org.incendo.cloud.annotations.CommandDescription
import org.incendo.cloud.annotations.suggestion.Suggestions
import org.incendo.cloud.context.CommandContext
import org.incendo.cloud.minecraft.extras.AudienceProvider
import org.incendo.cloud.minecraft.extras.MinecraftHelp


class HelpCommand {
    private lateinit var manager: CommandManager<CommandSender>
    private lateinit var minecraftHelp: MinecraftHelp<CommandSender>


    fun registerFeature(annotationParser: AnnotationParser<CommandSender>) {
        this.manager = annotationParser.manager()
        // Set up the help instance.
        this.setupHelp()

        // This will scan for `@Command` and `@Suggestions`.
        annotationParser.parse(this)
    }

    private fun setupHelp() {
        this.minecraftHelp =
            MinecraftHelp.builder<CommandSender>()
                // The command manager instance that is used to look up the commands.
                .commandManager(this.manager)
                .audienceProvider(AudienceProvider.nativeAudience())
                // The help command. This gets prefixed onto all the clickable queries.
                .commandPrefix("/ra help")
                // @CommandDescription holds a translation key, rendered in the locale of whoever reads the help.
                .descriptionDecorator { sender, key -> sender.translate(key) }
                // The labels of the help menu itself ("help", "page_out_of_range", ...).
                .messageProvider { sender, key, args ->
                    sender.translate(
                        "raceassist.help.$key",
                        *args.map { MessageArgument.string(it.key, it.value) }.toTypedArray()
                    )
                }
                .build()
    }

    @Suggestions("help_queries")
    fun suggestHelpQueries(
        ctx: CommandContext<CommandSender>,
        input: String
    ): List<String> {
        return manager.createHelpHandler()
            .queryRootIndex(ctx.sender())
            .entries()
            .map { it.syntax() }
    }

    @Command("ra help [query]")
    @CommandDescription("raceassist.command.help.description")
    fun commandHelp(
        sender: CommandSender,
        @Argument(value = "query", suggestions = "help_queries") @Greedy query: String?
    ) {
        // MinecraftHelp looks up the relevant help pages and displays them to the sender.
        minecraftHelp.queryCommands(query ?: "", sender)
    }
}
