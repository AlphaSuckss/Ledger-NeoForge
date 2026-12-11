package com.github.quiltservertools.ledger.compat.claims

import com.github.quiltservertools.ledger.compat.Compat
import com.github.quiltservertools.ledger.config.CompatSpec
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.ChunkPos

object ClaimCompat {
    private fun ftb() = Compat.enabled(Compat.FTB_CHUNKS, CompatSpec.ftbChunks)
    private fun openParties() = Compat.enabled(Compat.OPEN_PARTIES, CompatSpec.openPartiesAndClaims)

    fun available(): Boolean = Compat.isLoaded(Compat.FTB_CHUNKS) || Compat.isLoaded(Compat.OPEN_PARTIES)

    fun ownerAt(world: ResourceLocation?, pos: BlockPos): String? {
        if (world == null) return null
        return try {
            (if (ftb()) FtbChunksClaims.ownerAt(world, pos) else null)
                ?: if (openParties()) OpenPartiesClaims.ownerAt(world, pos) else null
        } catch (_: Throwable) {
            null
        }
    }

    fun claimChunks(name: String): MutableMap<ResourceLocation, MutableSet<ChunkPos>> {
        val result = HashMap<ResourceLocation, MutableSet<ChunkPos>>()
        try {
            if (ftb()) merge(result, FtbChunksClaims.claimChunks(name))
            if (openParties()) merge(result, OpenPartiesClaims.claimChunks(name))
        } catch (_: Throwable) {
        }
        return result
    }

    @Volatile
    private var cachedNames: Set<String> = emptySet()

    @Volatile
    private var namesAt = 0L

    fun claimNames(): Set<String> {
        val now = System.currentTimeMillis()
        if (namesAt != 0L && now - namesAt < NAMES_MILLIS) return cachedNames
        cachedNames = loadClaimNames()
        namesAt = now
        return cachedNames
    }

    private const val NAMES_MILLIS = 30_000L

    private fun loadClaimNames(): Set<String> {
        val names = sortedSetOf<String>()
        try {
            if (ftb()) names.addAll(FtbChunksClaims.claimNames())
            if (openParties()) names.addAll(OpenPartiesClaims.claimNames())
        } catch (_: Throwable) {
        }
        return names
    }

    private fun merge(
        into: MutableMap<ResourceLocation, MutableSet<ChunkPos>>,
        from: Map<ResourceLocation, Set<ChunkPos>>
    ) {
        from.forEach { (world, chunks) -> into.getOrPut(world) { HashSet() }.addAll(chunks) }
    }
}
