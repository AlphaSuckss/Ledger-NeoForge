package com.github.quiltservertools.ledger.network.packet.response

import com.github.quiltservertools.ledger.network.Networking
import com.github.quiltservertools.ledger.network.packet.LedgerPacketTypes
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer

data class ResponseS2CPacket(val content: ResponseContent) : CustomPacketPayload {
    override fun write(buf: FriendlyByteBuf) {
        buf.writeResourceLocation(content.type)
        buf.writeInt(content.response)
    }

    override fun id() = ID

    companion object {
        val ID: ResourceLocation = LedgerPacketTypes.RESPONSE.id

        fun sendResponse(content: ResponseContent, player: ServerPlayer) {
            Networking.send(player, ResponseS2CPacket(content))
        }
    }
}
