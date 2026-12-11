package com.github.quiltservertools.ledger.network.packet.handshake

import com.github.quiltservertools.ledger.network.Networking
import com.github.quiltservertools.ledger.network.packet.LedgerPacketTypes
import com.github.quiltservertools.ledger.network.packet.receiver.HandshakeC2SPacket
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer

object HandshakeChannel : Networking.PayloadHandler<CustomPacketPayload> {
    val ID: CustomPacketPayload.Type<CustomPacketPayload> = CustomPacketPayload.Type(LedgerPacketTypes.HANDSHAKE.id)
    val CODEC: StreamCodec<FriendlyByteBuf, CustomPacketPayload> = StreamCodec.of(
        { buf, payload -> (payload as HandshakeS2CPacket).write(buf) },
        { buf -> HandshakeC2SPacket(buf.readNbt()) }
    )

    override fun handle(payload: CustomPacketPayload, player: ServerPlayer) {
        if (payload is HandshakeC2SPacket) HandshakeC2SPacket.handle(payload, player)
    }
}
