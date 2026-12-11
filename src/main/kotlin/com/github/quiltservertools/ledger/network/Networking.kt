package com.github.quiltservertools.ledger.network

import com.github.quiltservertools.ledger.config.NetworkingSpec
import com.github.quiltservertools.ledger.config.config
import com.github.quiltservertools.ledger.network.packet.action.ActionS2CPacket
import com.github.quiltservertools.ledger.network.packet.handshake.HandshakeChannel
import com.github.quiltservertools.ledger.network.packet.receiver.InspectC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.PurgeC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.RollbackC2SPacket
import com.github.quiltservertools.ledger.network.packet.receiver.SearchC2SPacket
import com.github.quiltservertools.ledger.network.packet.response.ResponseS2CPacket
import io.netty.buffer.Unpooled
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraftforge.event.network.CustomPayloadEvent
import net.minecraftforge.network.ChannelBuilder
import net.minecraftforge.network.EventNetworkChannel
import net.minecraftforge.network.PacketDistributor
import java.util.function.Consumer

object Networking {
    private var networkedPlayers = mutableSetOf<ServerPlayer>()
    const val PROTOCOL_VERSION = 3

    fun interface PayloadHandler<T> {
        fun handle(payload: T, player: ServerPlayer)
    }

    private class Registration<T : CustomPacketPayload>(
        val channel: EventNetworkChannel,
        val codec: StreamCodec<FriendlyByteBuf, T>
    ) {
        @Suppress("UNCHECKED_CAST")
        fun send(player: ServerPlayer, payload: CustomPacketPayload) {
            val buf = FriendlyByteBuf(Unpooled.buffer())
            codec.encode(buf, payload as T)
            channel.send(buf, PacketDistributor.PLAYER.with(player))
        }
    }

    private class Receiver<T : CustomPacketPayload>(
        private val codec: StreamCodec<FriendlyByteBuf, T>,
        private val handler: PayloadHandler<T>
    ) : Consumer<CustomPayloadEvent> {
        override fun accept(event: CustomPayloadEvent) {
            val context = event.source
            val player = context.sender ?: return
            val payload = codec.decode(event.payload ?: return)
            context.enqueueWork { handler.handle(payload, player) }
            context.packetHandled = true
        }
    }

    private val registrations = HashMap<ResourceLocation, Registration<*>>()

    internal fun register() {
        channel(ActionS2CPacket.ID, ActionS2CPacket.CODEC, null)
        channel(ResponseS2CPacket.ID, ResponseS2CPacket.CODEC, null)

        if (config[NetworkingSpec.networking]) {
            channel(HandshakeChannel.ID, HandshakeChannel.CODEC, HandshakeChannel)
            channel(InspectC2SPacket.ID, InspectC2SPacket.CODEC, InspectC2SPacket)
            channel(SearchC2SPacket.ID, SearchC2SPacket.CODEC, SearchC2SPacket)
            channel(RollbackC2SPacket.ID, RollbackC2SPacket.CODEC, RollbackC2SPacket)
            channel(PurgeC2SPacket.ID, PurgeC2SPacket.CODEC, PurgeC2SPacket)
        } else {
            channel(HandshakeChannel.ID, HandshakeChannel.CODEC, null)
        }
    }

    private fun <T : CustomPacketPayload> channel(
        type: CustomPacketPayload.Type<T>,
        codec: StreamCodec<FriendlyByteBuf, T>,
        handler: PayloadHandler<T>?
    ) {
        val channel = ChannelBuilder.named(type.id())
            .networkProtocolVersion(PROTOCOL_VERSION)
            .optional()
            .eventNetworkChannel()
        if (handler != null) channel.addListener(Receiver(codec, handler))
        registrations[type.id()] = Registration(channel, codec)
    }

    fun send(player: ServerPlayer, payload: CustomPacketPayload) {
        registrations[payload.type().id()]?.send(player, payload)
    }

    fun ServerPlayer.hasNetworking() = networkedPlayers.contains(this)

    fun ServerPlayer.enableNetworking() = networkedPlayers.add(this)

    fun ServerPlayer.disableNetworking() = networkedPlayers.remove(this)
}
