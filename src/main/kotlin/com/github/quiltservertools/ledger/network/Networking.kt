package com.github.quiltservertools.ledger.network

import com.github.quiltservertools.ledger.config.NetworkingSpec
import com.github.quiltservertools.ledger.config.config
import com.github.quiltservertools.ledger.network.packet.action.ActionS2CPacket
import com.github.quiltservertools.ledger.network.packet.handshake.HandshakeS2CPacket
import com.github.quiltservertools.ledger.network.packet.receiver.HandshakeC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.InspectC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.PurgeC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.RollbackC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.SearchC2SPacket
import com.github.quiltservertools.ledger.network.packet.response.ResponseS2CPacket
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

object Networking {
    private var networkedPlayers = mutableSetOf<ServerPlayer>()
    const val PROTOCOL_VERSION = 3

    internal fun registerPayloads(event: RegisterPayloadHandlersEvent) {
        val registrar = event.registrar(PROTOCOL_VERSION.toString()).optional()

        registrar.playToClient(ActionS2CPacket.ID, ActionS2CPacket.CODEC) { _, _ -> }
        registrar.playToClient(HandshakeS2CPacket.ID, HandshakeS2CPacket.CODEC) { _, _ -> }
        registrar.playToClient(ResponseS2CPacket.ID, ResponseS2CPacket.CODEC) { _, _ -> }

        if (config[NetworkingSpec.networking]) {
            registrar.playToServer(InspectC2SPacket.ID, InspectC2SPacket.CODEC, InspectC2SPacket)
            registrar.playToServer(SearchC2SPacket.ID, SearchC2SPacket.CODEC, SearchC2SPacket)
            registrar.playToServer(HandshakeC2SPacket.ID, HandshakeC2SPacket.CODEC, HandshakeC2SPacket)
            registrar.playToServer(RollbackC2SPacket.ID, RollbackC2SPacket.CODEC, RollbackC2SPacket)
            registrar.playToServer(PurgeC2SPacket.ID, PurgeC2SPacket.CODEC, PurgeC2SPacket)
        }
    }

    fun ServerPlayer.hasNetworking() = networkedPlayers.contains(this)

    fun ServerPlayer.enableNetworking() = networkedPlayers.add(this)

    fun ServerPlayer.disableNetworking() = networkedPlayers.remove(this)
}
