package com.github.quiltservertools.ledger.network

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.config.NetworkingSpec
import com.github.quiltservertools.ledger.config.config
import com.github.quiltservertools.ledger.network.packet.action.ActionS2CPacket
import com.github.quiltservertools.ledger.network.packet.handshake.HandshakeChannel
import com.github.quiltservertools.ledger.network.packet.receiver.HandshakeC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.InspectC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.PurgeC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.RollbackC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.SearchC2SPacket
import com.github.quiltservertools.ledger.network.packet.response.ResponseS2CPacket
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.event.RegisterPayloadHandlerEvent
import net.neoforged.neoforge.network.handling.IPlayPayloadHandler
import net.neoforged.neoforge.network.registration.IDirectionAwarePayloadHandlerBuilder
import java.util.function.Consumer

object Networking {
    private var networkedPlayers = mutableSetOf<ServerPlayer>()
    const val PROTOCOL_VERSION = 3

    private fun <T : CustomPacketPayload> toClient(builder: IDirectionAwarePayloadHandlerBuilder<T, IPlayPayloadHandler<T>>) {
        builder.client { _, _ -> }
    }

    private fun <T : CustomPacketPayload> toServer(handler: IPlayPayloadHandler<T>) =
        Consumer<IDirectionAwarePayloadHandlerBuilder<T, IPlayPayloadHandler<T>>> { it.server(handler) }

    internal fun registerPayloads(event: RegisterPayloadHandlerEvent) {
        val registrar = event.registrar(Ledger.MOD_ID).versioned(PROTOCOL_VERSION.toString()).optional()

        registrar.play(ActionS2CPacket.ID, ActionS2CPacket.READER, ::toClient)
        registrar.play(ResponseS2CPacket.ID, ResponseS2CPacket.READER, ::toClient)

        if (config[NetworkingSpec.networking]) {
            registrar.play(HandshakeChannel.ID, HandshakeChannel.READER, HandshakeC2SPacket)
        } else {
            registrar.play(HandshakeChannel.ID, HandshakeChannel.READER, ::toClient)
        }

        if (config[NetworkingSpec.networking]) {
            registrar.play(InspectC2SPacket.ID, InspectC2SPacket.READER, toServer(InspectC2SPacket))
            registrar.play(SearchC2SPacket.ID, SearchC2SPacket.READER, toServer(SearchC2SPacket))
            registrar.play(RollbackC2SPacket.ID, RollbackC2SPacket.READER, toServer(RollbackC2SPacket))
            registrar.play(PurgeC2SPacket.ID, PurgeC2SPacket.READER, toServer(PurgeC2SPacket))
        }
    }

    fun ServerPlayer.hasNetworking() = networkedPlayers.contains(this)

    fun ServerPlayer.enableNetworking() = networkedPlayers.add(this)

    fun ServerPlayer.disableNetworking() = networkedPlayers.remove(this)
}
