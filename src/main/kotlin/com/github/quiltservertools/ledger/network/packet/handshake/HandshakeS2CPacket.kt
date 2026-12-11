package com.github.quiltservertools.ledger.network.packet.handshake

import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.protocol.common.custom.CustomPacketPayload

data class HandshakeS2CPacket(val content: HandshakeContent) : CustomPacketPayload {
    override fun write(buf: FriendlyByteBuf) {
        buf.writeInt(content.protocolVersion)

        buf.writeUtf(content.ledgerVersion)

        buf.writeInt(content.actions.size)

        for (action in content.actions) {
            buf.writeUtf(action)
        }
    }

    override fun id() = HandshakeChannel.ID
}
