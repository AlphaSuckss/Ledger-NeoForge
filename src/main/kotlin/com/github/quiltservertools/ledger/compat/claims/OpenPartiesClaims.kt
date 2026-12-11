package com.github.quiltservertools.ledger.compat.claims

import com.github.quiltservertools.ledger.Ledger
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.ChunkPos
import xaero.pac.common.server.api.OpenPACServerAPI
import xaero.pac.common.server.claims.player.api.IServerPlayerClaimInfoAPI
import java.util.UUID

object OpenPartiesClaims {
    private fun api() = OpenPACServerAPI.get(Ledger.server)

    private fun partyName(playerId: UUID): String? = api().partyManager.getPartyByMember(playerId)?.defaultName

    fun ownerAt(world: ResourceLocation, pos: BlockPos): String? {
        val claims = api().serverClaimsManager
        val claim = claims.get(world, pos) ?: return null
        val info = claims.getPlayerInfo(claim.playerId) ?: return null
        val party = partyName(claim.playerId)
        val name = info.playerUsername?.let(ClaimNames::clean) ?: claim.playerId.toString()
        return if (party != null) "$name [$party] (Open Parties)" else "$name (Open Parties)"
    }

    private fun matches(info: IServerPlayerClaimInfoAPI, name: String): Boolean {
        val wanted = ClaimNames.normalize(name)
        if (info.playerUsername?.let { ClaimNames.normalize(it) } == wanted) return true
        val party = partyName(info.playerId) ?: return false
        return ClaimNames.normalize(party) == wanted
    }

    fun claimChunks(name: String): Map<ResourceLocation, Set<ChunkPos>> {
        val result = HashMap<ResourceLocation, MutableSet<ChunkPos>>()
        api().serverClaimsManager.playerInfoStream.filter { matches(it, name) }.forEach { info ->
            info.stream.forEach { (world, dimension) ->
                val chunks = result.getOrPut(world) { HashSet() }
                dimension.stream.forEach { posList -> posList.stream.forEach { chunks.add(it) } }
            }
        }
        return result
    }

    fun claimNames(): Set<String> {
        val names = HashSet<String>()
        api().serverClaimsManager.playerInfoStream.filter { it.claimCount > 0 }.forEach { info ->
            info.playerUsername?.let { names.add(ClaimNames.display(it)) }
            partyName(info.playerId)?.let { names.add(ClaimNames.display(it)) }
        }
        return names
    }
}
