package com.github.quiltservertools.ledger.commands.arguments

import com.github.quiltservertools.ledger.actionutils.ActionSearchParams
import com.github.quiltservertools.ledger.commands.parameters.ActionParameter
import com.github.quiltservertools.ledger.commands.parameters.ClaimParameter
import com.github.quiltservertools.ledger.commands.parameters.DimensionParameter
import com.github.quiltservertools.ledger.commands.parameters.ObjectParameter
import com.github.quiltservertools.ledger.commands.parameters.RangeParameter
import com.github.quiltservertools.ledger.commands.parameters.RollbackStatusParameter
import com.github.quiltservertools.ledger.commands.parameters.SimpleParameter
import com.github.quiltservertools.ledger.commands.parameters.SourceParameter
import com.github.quiltservertools.ledger.commands.parameters.TimeParameter
import com.github.quiltservertools.ledger.compat.claims.ClaimCompat
import com.github.quiltservertools.ledger.utility.Negatable
import com.github.quiltservertools.ledger.utility.PlayerNames
import com.google.common.collect.HashMultimap
import com.mojang.brigadier.LiteralMessage
import com.mojang.brigadier.StringReader
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.exceptions.CommandSyntaxException
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.core.BlockPos
import net.minecraft.core.Vec3i
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.levelgen.structure.BoundingBox
import java.time.Instant
import java.util.*
import java.util.concurrent.CompletableFuture

object SearchParamArgument {
    private val paramSuggesters = HashMap<String, Parameter<*>>()

    init {
        paramSuggesters["action"] = NegatableParameter(ActionParameter())
        paramSuggesters["source"] = NegatableParameter(SourceParameter())
        paramSuggesters["range"] = Parameter(RangeParameter())
        paramSuggesters["object"] = NegatableParameter(ObjectParameter())
        paramSuggesters["world"] = NegatableParameter(DimensionParameter())
        paramSuggesters["before"] = Parameter(TimeParameter())
        paramSuggesters["after"] = Parameter(TimeParameter())
        paramSuggesters["rolledback"] = Parameter(RollbackStatusParameter())
        if (ClaimCompat.available()) paramSuggesters["claim"] = Parameter(ClaimParameter())
    }

    private val aliases = mapOf(
        "item" to "object",
        "block" to "object",
        "entity" to "object",
        "from" to "after",
        "to" to "before",
        "player" to "source",
        "radius" to "range"
    )

    fun argument(name: String): RequiredArgumentBuilder<CommandSourceStack, String> {
        return Commands.argument(name, StringArgumentType.greedyString())
            .suggests { context, builder ->
                val input = builder.input
                val tokenStart = maxOf(input.lastIndexOf(' ') + 1, builder.start)
                val token = input.substring(tokenStart)
                val colonIndex = token.indexOf(':')
                if (colonIndex == -1) {
                    return@suggests suggestCriteria(builder.createOffset(tokenStart)).buildFuture()
                }
                val criterion = token.substring(0, colonIndex).lowercase()
                val suggester = paramSuggesters[aliases[criterion] ?: criterion]
                    ?: return@suggests builder.buildFuture()
                suggester.listSuggestions(context, builder.createOffset(tokenStart + colonIndex + 1))
            }
    }

    @Suppress("UNCHECKED_CAST")
    fun get(input: String, source: CommandSourceStack): ActionSearchParams {
        val reader = StringReader(input)
        val result = HashMultimap.create<String, Any>()
        val filters = mutableListOf<Negatable<FilterWords.Filter>>()
        while (reader.canRead()) {
            reader.skipWhitespace()
            if (!reader.canRead()) break
            val start = reader.cursor
            while (reader.canRead() && reader.peek() != ':' && reader.peek() != ' ') {
                reader.skip()
            }
            val word = reader.string.substring(start, reader.cursor).lowercase()
            if (reader.canRead() && reader.peek() == ':') {
                reader.skip()
                val propertyName = aliases[word] ?: word
                val parameter = paramSuggesters[propertyName]
                    ?: throw SimpleCommandExceptionType(LiteralMessage("Unknown property value: $word"))
                        .create()
                val value =
                    if (parameter is NegatableParameter) parameter.parseNegatable(reader) else parameter.parse(reader)
                result.put(propertyName, value)
            } else {
                val filter = FilterWords.words[word.removePrefix("!")]
                    ?: throw SimpleCommandExceptionType(LiteralMessage("Unknown filter: $word")).create()
                filters.add(Negatable(filter, !word.startsWith('!')))
            }
        }

        val builder = ActionSearchParams.Builder()

        for (entry in result.entries()) {
            val param = entry.key
            val value = entry.value

            when (param) {
                "range" -> {
                    val range = value as Int - 1
                    builder.bounds = BoundingBox.fromCorners(
                        BlockPos.containing(source.position).subtract(Vec3i(range, range, range)),
                        BlockPos.containing(source.position).offset(Vec3i(range, range, range))
                    )
                    val world = Negatable.allow(source.level.dimension().location())
                    if (builder.worlds == null) builder.worlds = mutableSetOf(world) else builder.worlds!!.add(world)
                }
                "world" -> {
                    val world = value as Negatable<ResourceLocation>
                    if (builder.worlds == null) builder.worlds = mutableSetOf(world) else builder.worlds!!.add(world)
                }
                "object" -> {
                    val objectIds = (value as Negatable<List<ResourceLocation>>).property.map {
                        if (value.allowed) Negatable.allow(it) else Negatable.deny(it)
                    }.toMutableSet()

                    if (builder.objects == null) {
                        builder.objects = objectIds
                    } else {
                        builder.objects!!.addAll(objectIds)
                    }
                }
                "source" -> {
                    val sourceInput = value as Negatable<String>
                    if (sourceInput.property.startsWith('@')) {
                        val nonPlayer = Negatable(sourceInput.property.trim('@'), sourceInput.allowed)
                        if (builder.sourceNames == null) {
                            builder.sourceNames =
                                mutableSetOf(nonPlayer)
                        } else {
                            builder.sourceNames!!.add(nonPlayer)
                        }
                    } else {
                        val id = PlayerNames.id(sourceInput.property) ?: UUID.randomUUID()

                        if (id != null) {
                            val playerIdEntry = Negatable(id, sourceInput.allowed)
                            if (builder.sourcePlayerIds == null) {
                                builder.sourcePlayerIds =
                                    mutableSetOf(playerIdEntry)
                            } else {
                                builder.sourcePlayerIds!!.add(playerIdEntry)
                            }
                        }
                    }
                }
                "action" -> {
                    val action = value as Negatable<String>
                    if (builder.actions == null) {
                        builder.actions = mutableSetOf(action)
                    } else {
                        builder.actions!!.add(action)
                    }
                }
                "before" -> {
                    val time = value as Instant
                    builder.before = time
                }
                "after" -> {
                    val time = value as Instant
                    builder.after = time
                }
                "rolledback" -> {
                    val rolledBack = value as Boolean
                    builder.rolledBack = rolledBack
                }
                "claim" -> {
                    val chunks = builder.claimChunks ?: mutableMapOf()
                    ClaimCompat.claimChunks(value as String).forEach { (world, claimed) ->
                        chunks.getOrPut(world) { mutableSetOf() }.addAll(claimed)
                    }
                    builder.claimChunks = chunks
                }
            }
        }

        FilterWords.apply(builder, filters)

        return builder.build()
    }

    fun get(context: CommandContext<CommandSourceStack>, name: String): ActionSearchParams {
        val input = StringArgumentType.getString(context, name)
        return get(input, context.source)
    }

    private fun suggestCriteria(builder: SuggestionsBuilder): SuggestionsBuilder {
        if (builder.remaining.startsWith("!")) {
            val negated = builder.createOffset(builder.start + 1)
            suggestWords(negated, negated.remaining.lowercase())
            builder.add(negated)
            return builder
        }
        val input = builder.remaining.lowercase()
        for (param in paramSuggesters.keys + aliases.keys) {
            if (param.startsWith(input)) {
                builder.suggest("$param:", Component.translatable("text.ledger.parameter.$param.description"))
            }
        }
        suggestWords(builder, input)
        return builder
    }

    private fun suggestWords(builder: SuggestionsBuilder, input: String) {
        for (word in FilterWords.words.keys) {
            if (word.startsWith(input)) {
                builder.suggest(word, Component.translatable("text.ledger.filter.$word.description"))
            }
        }
    }

    private open class Parameter<T>(private val parameter: SimpleParameter<T>) {
        open fun listSuggestions(
            context: CommandContext<CommandSourceStack>,
            builder: SuggestionsBuilder
        ): CompletableFuture<Suggestions> {
            return try {
                parameter.getSuggestions(context, builder)
            } catch (e: CommandSyntaxException) {
                builder.buildFuture()
            }
        }

        open fun getRemaining(s: String): Int {
            val reader = StringReader(s)
            parameter.parse(reader)
            return reader.remainingLength
        }

        @Throws(CommandSyntaxException::class)
        open fun parse(reader: StringReader) = parameter.parse(reader)
    }

    private class NegatableParameter<T>(parameter: SimpleParameter<T>) : Parameter<T>(parameter) {
        override fun listSuggestions(
            context: CommandContext<CommandSourceStack>,
            builder: SuggestionsBuilder
        ): CompletableFuture<Suggestions> {
            val builder = if (builder.remaining.startsWith("!")) builder.createOffset(builder.start + 1) else builder
            return super.listSuggestions(context, builder)
        }

        override fun getRemaining(s: String): Int {
            val input = if (s.startsWith("!")) s.substring(1) else s
            return super.getRemaining(input)
        }

        @Throws(CommandSyntaxException::class)
        fun parseNegatable(reader: StringReader): Negatable<T> {
            if (!reader.canRead()) return Negatable.allow(parse(reader))
            return if (reader.peek() == '!') {
                reader.skip()
                Negatable.deny(super.parse(reader))
            } else {
                Negatable.allow(super.parse(reader))
            }
        }
    }
}
