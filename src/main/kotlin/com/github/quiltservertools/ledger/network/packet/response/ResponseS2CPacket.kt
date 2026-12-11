package com.github.quiltservertools.ledger.network.packet.response

import com.github.quiltservertools.ledger.network.packet.LedgerPacketTypes
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.PacketDistributor

data class ResponseS2CPacket(val content: ResponseContent) : CustomPacketPayload {
    override fun write(buf: FriendlyByteBuf) {
        buf.writeResourceLocation(content.type)
        buf.writeInt(content.response)
    }

    override fun id() = ID

    companion object {
        val ID: ResourceLocation = LedgerPacketTypes.RESPONSE.id
        val READER = FriendlyByteBuf.Reader<ResponseS2CPacket> { TODO() }

        fun sendResponse(content: ResponseContent, player: ServerPlayer) {
            PacketDistributor.PLAYER.with(player).send(ResponseS2CPacket(content))
        }
    }
}
