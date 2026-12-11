package com.github.quiltservertools.ledger.compat.claims

import com.github.quiltservertools.ledger.utility.PlayerNames
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI
import dev.ftb.mods.ftblibrary.math.ChunkDimPos
import dev.ftb.mods.ftbteams.api.Team
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.ChunkPos
import java.util.UUID

object FtbChunksClaims {
    private fun manager() = FTBChunksAPI.api().takeIf { it.isManagerLoaded }?.manager

    fun ownerAt(world: ResourceLocation, pos: BlockPos): String? {
        val dimension = ResourceKey.create(Registries.DIMENSION, world)
        val team = manager()?.getChunk(ChunkDimPos(dimension, pos.x shr 4, pos.z shr 4))?.teamData?.team ?: return null
        return "${team.name.string} (FTB Chunks)"
    }

    private fun nameMatches(team: Team, wanted: String) =
        ClaimNames.normalize(team.shortName) == wanted || ClaimNames.normalize(team.name.string) == wanted

    private fun playerId(name: String): UUID? = PlayerNames.id(name)

    fun claimChunks(name: String): Map<ResourceLocation, Set<ChunkPos>> {
        val claimed = manager()?.allClaimedChunks ?: return emptyMap()
        val teams = claimed.mapNotNull { it.teamData?.team }.associateBy { it.id }.values
        val wanted = ClaimNames.normalize(name)
        var matching = teams.filter { nameMatches(it, wanted) }.map { it.id }.toSet()
        if (matching.isEmpty()) {
            val id = playerId(name) ?: return emptyMap()
            matching = teams.filter { it.owner == id || it.members.contains(id) }.map { it.id }.toSet()
        }

        val result = HashMap<ResourceLocation, MutableSet<ChunkPos>>()
        claimed.forEach { chunk ->
            val team = chunk.teamData?.team ?: return@forEach
            if (team.id in matching) {
                result.getOrPut(chunk.pos.dimension().location()) { HashSet() }.add(chunk.pos.chunkPos())
            }
        }
        return result
    }

    fun claimNames(): Set<String> = manager()?.allClaimedChunks
        ?.mapNotNull { it.teamData?.team?.shortName }
        ?.map(ClaimNames::display)
        ?.toSet() ?: emptySet()
}
