package com.github.quiltservertools.ledger.network.packet.handshake

import com.github.quiltservertools.ledger.network.packet.LedgerPacketTypes
import com.github.quiltservertools.ledger.network.packet.receiver.HandshakeC2SPacket
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.resources.ResourceLocation

object HandshakeChannel {
    val ID: ResourceLocation = LedgerPacketTypes.HANDSHAKE.id
    val READER = FriendlyByteBuf.Reader { HandshakeC2SPacket(it.readNbt()) }
}
