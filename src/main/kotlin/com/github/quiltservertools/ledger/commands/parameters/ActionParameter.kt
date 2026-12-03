package com.github.quiltservertools.ledger.commands.parameters

import com.github.quiltservertools.ledger.registry.ActionRegistry
import com.mojang.brigadier.StringReader
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.SharedSuggestionProvider
import java.util.concurrent.CompletableFuture

class ActionParameter : SimpleParameter<String>() {
    override fun getSuggestions(
        context: CommandContext<CommandSourceStack>,
        builder: SuggestionsBuilder
    ): CompletableFuture<Suggestions> {
        val types = ActionRegistry.getTypes()
        return SharedSuggestionProvider.suggest(
            types,
            builder
        )
    }

    override fun parse(stringReader: StringReader): String = StringArgumentType.word().parse(stringReader)
}
