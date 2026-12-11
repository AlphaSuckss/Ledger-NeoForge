package com.github.quiltservertools.ledger.network.packet.receiver

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.logInfo
import com.github.quiltservertools.ledger.network.Networking
import com.github.quiltservertools.ledger.network.Networking.enableNetworking
import com.github.quiltservertools.ledger.network.packet.handshake.HandshakeChannel
import com.github.quiltservertools.ledger.network.packet.handshake.HandshakeContent
import com.github.quiltservertools.ledger.network.packet.handshake.ModInfo
import com.github.quiltservertools.ledger.platform.Permissions
import com.github.quiltservertools.ledger.registry.ActionRegistry
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.handling.IPlayPayloadHandler
import net.neoforged.neoforge.network.handling.PlayPayloadContext
import java.util.*

data class HandshakeC2SPacket(val nbt: CompoundTag?) : CustomPacketPayload {
    override fun write(buf: FriendlyByteBuf) {
        buf.writeNbt(nbt)
    }

    override fun id() = HandshakeChannel.ID

    companion object : IPlayPayloadHandler<HandshakeC2SPacket> {
        override fun handle(payload: HandshakeC2SPacket, context: PlayPayloadContext) {
            val player = context.player().orElse(null) as? ServerPlayer ?: return
            context.workHandler().execute { handle(payload, player) }
        }

        private fun handle(payload: HandshakeC2SPacket, player: ServerPlayer) {
            if (!Permissions.check(player, "ledger.networking", CommandConsts.PERMISSION_LEVEL)) return
            val info = readInfo(payload.nbt)
            if (info.isPresent) {
                val modid = info.get().modid
                val modVersion = info.get().version
                val ledgerVersion = Ledger.version
                if (Networking.PROTOCOL_VERSION == info.get().protocolVersion) {
                    logInfo("${player.name.string} joined the server with a Ledger compatible client mod")
                    logInfo("Mod: $modid, Version: $modVersion")

                    val packet = com.github.quiltservertools.ledger.network.packet.handshake.HandshakeS2CPacket(
                        HandshakeContent(
                            Networking.PROTOCOL_VERSION,
                            ledgerVersion,
                            ActionRegistry.getTypes().toList()
                        )
                    )
                    PacketDistributor.PLAYER.with(player).send(packet)
                    player.enableNetworking()
                } else {
                    player.displayClientMessage(
                        Component.translatable(
                            "text.ledger.network.protocols_mismatched",
                            Networking.PROTOCOL_VERSION,
                            info.get().protocolVersion
                        ),
                            false
                    )
                    logInfo(
                        "${player.name.string} joined the server with a Ledger compatible client mod, " +
                            "but has a mismatched protocol: Ledger protocol version: ${Networking.PROTOCOL_VERSION}" +
                            ", Client mod protocol version ${info.get().protocolVersion}"
                    )
                }
            } else {
                player.displayClientMessage(Component.translatable("text.ledger.network.no_mod_info"), false)
            }
        }
        private fun readInfo(nbt: CompoundTag?): Optional<ModInfo> {
            if (nbt == null) {
                return Optional.empty()
            }

            return Optional.of(
                ModInfo(nbt.getString("modid"), nbt.getString("version"), nbt.getInt("protocol_version"))
            )
        }
    }
}
