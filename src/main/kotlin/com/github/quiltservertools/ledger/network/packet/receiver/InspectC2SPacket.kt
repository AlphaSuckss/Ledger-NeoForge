package com.github.quiltservertools.ledger.network.packet.receiver

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.database.DatabaseManager
import com.github.quiltservertools.ledger.network.packet.LedgerPacketTypes
import com.github.quiltservertools.ledger.network.packet.action.ActionS2CPacket
import com.github.quiltservertools.ledger.network.packet.response.ResponseCodes
import com.github.quiltservertools.ledger.network.packet.response.ResponseContent
import com.github.quiltservertools.ledger.network.packet.response.ResponseS2CPacket
import com.github.quiltservertools.ledger.platform.Permissions
import com.github.quiltservertools.ledger.utility.getInspectResults
import kotlinx.coroutines.launch
import net.minecraft.core.BlockPos
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.handling.IPlayPayloadHandler
import net.neoforged.neoforge.network.handling.PlayPayloadContext

data class InspectC2SPacket(val pos: BlockPos, val pages: Int) : CustomPacketPayload {

    override fun write(buf: FriendlyByteBuf) {
        buf.writeBlockPos(pos)
        buf.writeInt(pages)
    }

    override fun id() = ID

    companion object : IPlayPayloadHandler<InspectC2SPacket> {
        val ID: ResourceLocation = LedgerPacketTypes.INSPECT_POS.id
        val READER = FriendlyByteBuf.Reader { InspectC2SPacket(it.readBlockPos(), it.readInt()) }

        override fun handle(payload: InspectC2SPacket, context: PlayPayloadContext) {
            val player = context.player().orElse(null) as? ServerPlayer ?: return
            context.workHandler().execute { handle(payload, player) }
        }

        private fun handle(payload: InspectC2SPacket, player: ServerPlayer) {
            if (!Permissions.check(player, "ledger.networking", CommandConsts.PERMISSION_LEVEL) ||
                !Permissions.check(player, "ledger.commands.inspect", CommandConsts.PERMISSION_LEVEL)
            ) {
                ResponseS2CPacket.sendResponse(
                    ResponseContent(
                        LedgerPacketTypes.INSPECT_POS.id,
                        ResponseCodes.NO_PERMISSION.code
                    ),
                    player
                )
                return
            }
            ResponseS2CPacket.sendResponse(
                ResponseContent(LedgerPacketTypes.INSPECT_POS.id, ResponseCodes.EXECUTING.code),
                player
            )

            Ledger.launch {
                val results = player.getInspectResults(payload.pos)
                DatabaseManager.forEachSearchChunk(results.searchParams, 1, minOf(payload.pages, results.pages)) {
                    it.forEach { action -> PacketDistributor.PLAYER.with(player).send(ActionS2CPacket(action)) }
                }
                ResponseS2CPacket.sendResponse(
                    ResponseContent(LedgerPacketTypes.INSPECT_POS.id, ResponseCodes.COMPLETED.code),
                    player
                )
            }
        }
    }
}
