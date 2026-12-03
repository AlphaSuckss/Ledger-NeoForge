package com.github.quiltservertools.ledger.network.packet.receiver

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.commands.arguments.SearchParamArgument
import com.github.quiltservertools.ledger.database.DatabaseManager
import com.github.quiltservertools.ledger.network.packet.LedgerPacketTypes
import com.github.quiltservertools.ledger.network.packet.response.ResponseCodes
import com.github.quiltservertools.ledger.network.packet.response.ResponseContent
import com.github.quiltservertools.ledger.network.packet.response.ResponseS2CPacket
import com.github.quiltservertools.ledger.platform.Permissions
import kotlinx.coroutines.launch
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.handling.IPayloadContext
import net.neoforged.neoforge.network.handling.IPayloadHandler

data class RollbackC2SPacket(val input: String) : CustomPacketPayload {

    override fun type() = ID

    companion object : IPayloadHandler<RollbackC2SPacket> {
        val ID: CustomPacketPayload.Type<RollbackC2SPacket> = CustomPacketPayload.Type(LedgerPacketTypes.ROLLBACK.id)
        val CODEC: StreamCodec<FriendlyByteBuf, RollbackC2SPacket> = CustomPacketPayload.codec({ _, _ -> TODO() }, {
            RollbackC2SPacket(it.readUtf())
        })

        override fun handle(payload: RollbackC2SPacket, context: IPayloadContext) {
            val player = context.player() as ServerPlayer
            if (!Permissions.check(player, "ledger.networking", CommandConsts.PERMISSION_LEVEL) ||
                !Permissions.check(player, "ledger.commands.purge", CommandConsts.PERMISSION_LEVEL)
            ) {
                ResponseS2CPacket.sendResponse(
                    ResponseContent(LedgerPacketTypes.PURGE.id, ResponseCodes.NO_PERMISSION.code),
                    player
                )
                return
            }

            val params = SearchParamArgument.get(payload.input, player.createCommandSourceStack())

            ResponseS2CPacket.sendResponse(
                ResponseContent(LedgerPacketTypes.PURGE.id, ResponseCodes.EXECUTING.code),
                player
            )

            Ledger.launch {
                DatabaseManager.purgeActions(params)

                ResponseS2CPacket.sendResponse(
                    ResponseContent(LedgerPacketTypes.PURGE.id, ResponseCodes.COMPLETED.code),
                    player
                )
            }
        }
    }
}
