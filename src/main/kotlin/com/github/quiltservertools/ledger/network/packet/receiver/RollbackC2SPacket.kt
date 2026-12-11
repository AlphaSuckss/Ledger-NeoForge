package com.github.quiltservertools.ledger.network.packet.receiver

import com.github.quiltservertools.ledger.actionutils.Preview
import com.github.quiltservertools.ledger.actionutils.RollbackManager
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.commands.arguments.SearchParamArgument
import com.github.quiltservertools.ledger.network.packet.LedgerPacketTypes
import com.github.quiltservertools.ledger.network.packet.response.ResponseCodes
import com.github.quiltservertools.ledger.network.packet.response.ResponseContent
import com.github.quiltservertools.ledger.network.packet.response.ResponseS2CPacket
import com.github.quiltservertools.ledger.platform.Permissions
import com.mojang.brigadier.exceptions.CommandSyntaxException
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.chat.ComponentUtils
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.handling.IPlayPayloadHandler
import net.neoforged.neoforge.network.handling.PlayPayloadContext

data class RollbackC2SPacket(val restore: Boolean, val input: String) : CustomPacketPayload {

    override fun write(buf: FriendlyByteBuf) {
        buf.writeBoolean(restore)
        buf.writeUtf(input)
    }

    override fun id() = ID

    companion object : IPlayPayloadHandler<RollbackC2SPacket> {
        val ID: ResourceLocation = LedgerPacketTypes.ROLLBACK.id
        val READER = FriendlyByteBuf.Reader { RollbackC2SPacket(it.readBoolean(), it.readUtf()) }

        private fun respond(player: ServerPlayer, code: ResponseCodes) =
            ResponseS2CPacket.sendResponse(ResponseContent(LedgerPacketTypes.ROLLBACK.id, code.code), player)

        override fun handle(payload: RollbackC2SPacket, context: PlayPayloadContext) {
            val player = context.player().orElse(null) as? ServerPlayer ?: return
            context.workHandler().execute { handle(payload, player) }
        }

        private fun handle(payload: RollbackC2SPacket, player: ServerPlayer) {
            if (!Permissions.check(player, "ledger.networking", CommandConsts.PERMISSION_LEVEL) ||
                !Permissions.check(player, "ledger.commands.rollback", CommandConsts.PERMISSION_LEVEL)
            ) {
                respond(player, ResponseCodes.NO_PERMISSION)
                return
            }

            val source = player.createCommandSourceStack()
            val params = try {
                SearchParamArgument.get(payload.input, source).also { it.ensureSpecific() }
            } catch (e: CommandSyntaxException) {
                source.sendFailure(ComponentUtils.fromMessage(e.rawMessage))
                respond(player, ResponseCodes.ERROR)
                return
            }

            respond(player, ResponseCodes.EXECUTING)
            val type = if (payload.restore) Preview.Type.RESTORE else Preview.Type.ROLLBACK
            RollbackManager.run(source, type, params) { finished ->
                respond(player, if (finished) ResponseCodes.COMPLETED else ResponseCodes.ERROR)
            }
        }
    }
}
