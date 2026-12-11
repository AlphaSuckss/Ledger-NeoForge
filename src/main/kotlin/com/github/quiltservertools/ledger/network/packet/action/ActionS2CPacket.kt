package com.github.quiltservertools.ledger.network.packet.action

import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.network.packet.LedgerPacketTypes
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation

data class ActionS2CPacket(val content: ActionType) : CustomPacketPayload {
    override fun write(buf: FriendlyByteBuf) {
        buf.writeBlockPos(content.pos)
        buf.writeUtf(content.identifier)
        buf.writeResourceLocation(content.world)
        buf.writeResourceLocation(content.oldObjectIdentifier)
        buf.writeResourceLocation(content.objectIdentifier)
        buf.writeUtf(content.sourceProfile?.name ?: "@" + content.sourceName)
        buf.writeLong(content.timestamp.epochSecond)
        buf.writeBoolean(content.rolledBack)
        buf.writeUtf(content.extraData ?: "")
    }

    override fun id() = ID

    companion object {
        val ID: ResourceLocation = LedgerPacketTypes.ACTION.id
        val READER = FriendlyByteBuf.Reader<ActionS2CPacket> { TODO() }
    }
}
