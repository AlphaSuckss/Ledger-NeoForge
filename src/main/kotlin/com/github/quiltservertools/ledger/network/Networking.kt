package com.github.quiltservertools.ledger.network

import com.github.quiltservertools.ledger.config.NetworkingSpec
import com.github.quiltservertools.ledger.config.config
import com.github.quiltservertools.ledger.network.packet.LedgerPayload
import com.github.quiltservertools.ledger.network.packet.action.ActionS2CPacket
import com.github.quiltservertools.ledger.network.packet.handshake.HandshakeChannel
import com.github.quiltservertools.ledger.network.packet.receiver.HandshakeC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.InspectC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.PurgeC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.RollbackC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.SearchC2SPacket
import com.github.quiltservertools.ledger.network.packet.response.ResponseS2CPacket
import com.github.quiltservertools.ledger.utility.guard
import io.netty.buffer.Unpooled
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraftforge.network.NetworkEvent
import net.minecraftforge.network.NetworkRegistry
import java.util.function.Consumer

object Networking {
    private var networkedPlayers = mutableSetOf<ServerPlayer>()
    const val PROTOCOL_VERSION = 3

    fun interface PayloadHandler<T> {
        fun handle(payload: T, player: ServerPlayer)
    }

    private class Receiver<T : LedgerPayload>(
        private val reader: FriendlyByteBuf.Reader<T>,
        private val handler: PayloadHandler<T>
    ) : Consumer<NetworkEvent.ClientCustomPayloadEvent> {
        override fun accept(event: NetworkEvent.ClientCustomPayloadEvent) {
            val context = event.source.get()
            val player = context.sender ?: return
            val payload = reader.apply(event.payload ?: return)
            context.enqueueWork { guard("Networking") { handler.handle(payload, player) } }
            context.packetHandled = true
        }
    }

    internal fun register() {
        channel(ActionS2CPacket.ID, null)
        channel(ResponseS2CPacket.ID, null)

        if (config[NetworkingSpec.networking]) {
            channel(HandshakeChannel.ID, Receiver(HandshakeChannel.READER, HandshakeC2SPacket))
            channel(InspectC2SPacket.ID, Receiver(InspectC2SPacket.READER, InspectC2SPacket))
            channel(SearchC2SPacket.ID, Receiver(SearchC2SPacket.READER, SearchC2SPacket))
            channel(RollbackC2SPacket.ID, Receiver(RollbackC2SPacket.READER, RollbackC2SPacket))
            channel(PurgeC2SPacket.ID, Receiver(PurgeC2SPacket.READER, PurgeC2SPacket))
        } else {
            channel(HandshakeChannel.ID, null)
        }
    }

    private fun channel(id: ResourceLocation, receiver: Receiver<*>?) {
        val version = PROTOCOL_VERSION.toString()
        val channel = NetworkRegistry.ChannelBuilder.named(id)
            .networkProtocolVersion { version }
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(version))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(version))
            .eventNetworkChannel()
        if (receiver != null) channel.addListener(receiver)
    }

    fun send(player: ServerPlayer, payload: LedgerPayload) {
        val buf = FriendlyByteBuf(Unpooled.buffer())
        payload.write(buf)
        player.connection.send(ClientboundCustomPayloadPacket(payload.id(), buf))
    }

    fun ServerPlayer.hasNetworking() = networkedPlayers.contains(this)

    fun ServerPlayer.enableNetworking() = networkedPlayers.add(this)

    fun ServerPlayer.disableNetworking() = networkedPlayers.remove(this)
}
