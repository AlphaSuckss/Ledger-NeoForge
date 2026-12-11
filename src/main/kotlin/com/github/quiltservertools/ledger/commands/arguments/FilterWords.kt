package com.github.quiltservertools.ledger.commands.arguments

import com.github.quiltservertools.ledger.actionutils.ActionSearchParams
import com.github.quiltservertools.ledger.database.DatabaseManager
import com.github.quiltservertools.ledger.registry.ActionRegistry
import com.github.quiltservertools.ledger.utility.Negatable
import com.github.quiltservertools.ledger.utility.Sources
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.BlockTags
import net.minecraft.tags.TagKey
import net.minecraft.world.level.block.Block

object FilterWords {
    class Filter(
        val actions: List<String> = listOf(),
        val sources: List<String> = listOf(),
        val blockTag: TagKey<Block>? = null
    )

    val words: Map<String, Filter> = linkedMapOf(
        "break" to Filter(actions = listOf("block-break")),
        "place" to Filter(actions = listOf("block-place")),
        "explosion" to Filter(sources = Sources.EXPLOSIONS.toList()),
        "container" to Filter(actions = listOf("item-insert", "item-remove")),
        "kill" to Filter(actions = listOf("entity-kill")),
        "death" to Filter(actions = listOf("player-death")),
        "drop" to Filter(actions = listOf("item-drop")),
        "pickup" to Filter(actions = listOf("item-pick-up")),
        "sign" to Filter(blockTag = BlockTags.ALL_SIGNS),
        "book" to Filter(actions = listOf("book-edit")),
        "spawn" to Filter(actions = listOf("entity-spawn")),
        "tame" to Filter(actions = listOf("entity-tame")),
        "lost" to Filter(actions = listOf("entity-lost")),
        "piston" to Filter(sources = listOf("piston")),
        "dispenser" to Filter(sources = listOf("dispenser")),
        "fire" to Filter(sources = listOf(Sources.FIRE)),
        "water" to Filter(sources = listOf("water")),
        "lava" to Filter(sources = listOf("lava")),
    )

    fun apply(builder: ActionSearchParams.Builder, filters: Collection<Negatable<Filter>>) {
        if (filters.isEmpty()) return

        val actions = mutableSetOf<Negatable<String>>()
        val sources = mutableSetOf<Negatable<String>>()
        val objects = mutableSetOf<Negatable<ResourceLocation>>()

        for (entry in filters) {
            val filter = entry.property
            filter.actions.forEach { actions.add(Negatable(it, entry.allowed)) }
            filter.sources.forEach { sources.add(Negatable(it, entry.allowed)) }
            filter.blockTag?.let { tag ->
                BuiltInRegistries.BLOCK.getTagOrEmpty(tag).forEach {
                    objects.add(Negatable(BuiltInRegistries.BLOCK.getKey(it.value()), entry.allowed))
                }
            }
        }

        val knownActions = prune(actions, ActionRegistry.getTypes())
        val knownSources = prune(sources, DatabaseManager.getKnownSources())

        if (knownActions.isNotEmpty()) {
            builder.actions = (builder.actions ?: mutableSetOf()).apply { addAll(knownActions) }
        }
        if (knownSources.isNotEmpty()) {
            builder.sourceNames = (builder.sourceNames ?: mutableSetOf()).apply { addAll(knownSources) }
        }
        if (objects.isNotEmpty()) {
            builder.objects = (builder.objects ?: mutableSetOf()).apply { addAll(objects) }
        }
    }

    private fun <T> prune(values: Set<Negatable<T>>, known: Set<T>): Set<Negatable<T>> {
        val allowed = values.filter { it.allowed }
        val knownAllowed = allowed.filter { it.property in known }.ifEmpty { allowed }
        val knownDenied = values.filter { !it.allowed && it.property in known }
        return (knownAllowed + knownDenied).toSet()
    }
}
