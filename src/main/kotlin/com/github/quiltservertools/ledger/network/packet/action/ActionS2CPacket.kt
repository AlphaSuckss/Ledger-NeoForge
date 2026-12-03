package com.github.quiltservertools.ledger.network.packet.action

import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.network.packet.LedgerPacketTypes
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload

data class ActionS2CPacket(val content: ActionType) : CustomPacketPayload {
    private fun write(buf: FriendlyByteBuf?) {
        buf?.writeBlockPos(content.pos)
        buf?.writeUtf(content.identifier)
        buf?.writeResourceLocation(content.world)
        buf?.writeResourceLocation(content.oldObjectIdentifier)
        buf?.writeResourceLocation(content.objectIdentifier)
        buf?.writeUtf(content.sourceProfile?.name ?: "@" + content.sourceName)
        buf?.writeLong(content.timestamp.epochSecond)
        buf?.writeBoolean(content.rolledBack)
        buf?.writeUtf(content.extraData ?: "")
    }

    override fun type() = ID

    companion object {
        val ID: CustomPacketPayload.Type<ActionS2CPacket> = CustomPacketPayload.Type(LedgerPacketTypes.ACTION.id)
        val CODEC: StreamCodec<FriendlyByteBuf, ActionS2CPacket> = CustomPacketPayload.codec(
            ActionS2CPacket::write
        ) { _: FriendlyByteBuf? -> TODO() }
    }
}
