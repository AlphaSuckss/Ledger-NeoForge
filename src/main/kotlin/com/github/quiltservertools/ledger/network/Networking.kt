package com.github.quiltservertools.ledger.network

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
import com.github.quiltservertools.ledger.utility.guard
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.NetworkRegistry

object Networking {
    private var networkedPlayers = mutableSetOf<ServerPlayer>()
    const val PROTOCOL_VERSION = 3

    fun interface PayloadHandler<T> {
        fun handle(payload: T, player: ServerPlayer)
    }

    private class Receiver<T : CustomPacketPayload>(
        val type: Class<T>,
        val reader: FriendlyByteBuf.Reader<T>,
        val handler: PayloadHandler<T>
    ) {
        fun dispatch(payload: CustomPacketPayload, player: ServerPlayer) {
            val typed = type.cast(payload)
            player.server.execute { guard("Networking") { handler.handle(typed, player) } }
        }
    }

    private val receivers = HashMap<ResourceLocation, Receiver<*>>()

    internal fun register() {
        channel(ActionS2CPacket.ID)
        channel(ResponseS2CPacket.ID)
        channel(HandshakeChannel.ID)

        if (config[NetworkingSpec.networking]) {
            receive(HandshakeChannel.ID, HandshakeC2SPacket::class.java, HandshakeChannel.READER, HandshakeC2SPacket)
            receive(InspectC2SPacket.ID, InspectC2SPacket::class.java, InspectC2SPacket.READER, InspectC2SPacket)
            receive(SearchC2SPacket.ID, SearchC2SPacket::class.java, SearchC2SPacket.READER, SearchC2SPacket)
            receive(RollbackC2SPacket.ID, RollbackC2SPacket::class.java, RollbackC2SPacket.READER, RollbackC2SPacket)
            receive(PurgeC2SPacket.ID, PurgeC2SPacket::class.java, PurgeC2SPacket.READER, PurgeC2SPacket)
        }
    }

    private fun channel(id: ResourceLocation) {
        val version = PROTOCOL_VERSION.toString()
        NetworkRegistry.ChannelBuilder.named(id)
            .networkProtocolVersion { version }
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(version))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(version))
            .eventNetworkChannel()
    }

    private fun <T : CustomPacketPayload> receive(
        id: ResourceLocation,
        type: Class<T>,
        reader: FriendlyByteBuf.Reader<T>,
        handler: PayloadHandler<T>
    ) {
        if (id != HandshakeChannel.ID) channel(id)
        receivers[id] = Receiver(type, reader, handler)
    }

    @JvmStatic
    fun read(id: ResourceLocation, buf: FriendlyByteBuf): CustomPacketPayload? = receivers[id]?.reader?.apply(buf)

    @JvmStatic
    fun receive(payload: CustomPacketPayload, player: ServerPlayer): Boolean {
        val receiver = receivers[payload.id()] ?: return false
        if (!receiver.type.isInstance(payload)) return false
        receiver.dispatch(payload, player)
        return true
    }

    fun send(player: ServerPlayer, payload: CustomPacketPayload) {
        player.connection.send(ClientboundCustomPayloadPacket(payload))
    }

    fun ServerPlayer.hasNetworking() = networkedPlayers.contains(this)

    fun ServerPlayer.enableNetworking() = networkedPlayers.add(this)

    fun ServerPlayer.disableNetworking() = networkedPlayers.remove(this)
}
