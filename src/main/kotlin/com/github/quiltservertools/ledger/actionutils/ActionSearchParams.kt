package com.github.quiltservertools.ledger.actionutils

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.config.maxSearchRadius
import com.github.quiltservertools.ledger.utility.Negatable
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.levelgen.structure.BoundingBox
import java.time.Instant
import java.util.*
import kotlin.math.max

data class ActionSearchParams(
    val bounds: BoundingBox?,
    val before: Instant?,
    val after: Instant?,
    val rolledBack: Boolean?,
    var actions: MutableSet<Negatable<String>>?,
    var objects: MutableSet<Negatable<ResourceLocation>>?,
    var sourceNames: MutableSet<Negatable<String>>?,
    var sourcePlayerIds: MutableSet<Negatable<UUID>>?,
    var worlds: MutableSet<Negatable<ResourceLocation>>?
) {
    private constructor(builder: Builder) : this(
        builder.bounds,
        builder.before,
        builder.after,
        builder.rolledBack,
        builder.actions,
        builder.objects,
        builder.sourceNames,
        builder.sourcePlayerIds,
        builder.worlds
    ) {
        claimChunks = builder.claimChunks
    }

    var claimChunks: MutableMap<ResourceLocation, MutableSet<ChunkPos>>? = null

    fun ensureSpecific() {
        if (bounds == null && claimChunks == null) {
            throw SimpleCommandExceptionType(Component.translatable("error.ledger.unspecific.range")).create()
        }
        val range = bounds?.let { (max(it.xSpan, max(it.ySpan, it.zSpan)) + 1) / 2 } ?: 0
        if (range > Ledger.config.maxSearchRadius()) {
            throw SimpleCommandExceptionType(
                Component.translatable("error.ledger.unspecific.range_to_big", Ledger.config.maxSearchRadius())
            ).create()
        }
        if (sourceNames == null && sourcePlayerIds == null && after == null && before == null) {
            throw SimpleCommandExceptionType(Component.translatable("error.ledger.unspecific.source_or_time")).create()
        }
    }

    companion object {
        inline fun build(block: Builder.() -> Unit) = Builder().apply(block).build()
    }

    class Builder {
        var bounds: BoundingBox? = null
        var before: Instant? = null
        var after: Instant? = null
        var rolledBack: Boolean? = null
        var actions: MutableSet<Negatable<String>>? = null
        var objects: MutableSet<Negatable<ResourceLocation>>? = null
        var sourceNames: MutableSet<Negatable<String>>? = null
        var sourcePlayerIds: MutableSet<Negatable<UUID>>? = null
        var worlds: MutableSet<Negatable<ResourceLocation>>? = null
        var claimChunks: MutableMap<ResourceLocation, MutableSet<ChunkPos>>? = null

        fun build() = ActionSearchParams(this)
    }
}
