package com.github.quiltservertools.ledger.network.packet.receiver

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.commands.arguments.SearchParamArgument
import com.github.quiltservertools.ledger.config.SearchSpec
import com.github.quiltservertools.ledger.database.DatabaseManager
import com.github.quiltservertools.ledger.logWarn
import com.github.quiltservertools.ledger.network.packet.LedgerPacketTypes
import com.github.quiltservertools.ledger.network.packet.response.ResponseCodes
import com.github.quiltservertools.ledger.network.packet.response.ResponseContent
import com.github.quiltservertools.ledger.network.packet.response.ResponseS2CPacket
import com.github.quiltservertools.ledger.platform.Permissions
import com.mojang.brigadier.exceptions.CommandSyntaxException
import kotlinx.coroutines.launch
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.chat.ComponentUtils
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.handling.IPlayPayloadHandler
import net.neoforged.neoforge.network.handling.PlayPayloadContext

data class PurgeC2SPacket(val input: String) : CustomPacketPayload {

    override fun write(buf: FriendlyByteBuf) {
        buf.writeUtf(input)
    }

    override fun id() = ID

    companion object : IPlayPayloadHandler<PurgeC2SPacket> {
        val ID: ResourceLocation = LedgerPacketTypes.PURGE.id
        val READER = FriendlyByteBuf.Reader { PurgeC2SPacket(it.readUtf()) }

        private fun respond(player: ServerPlayer, code: ResponseCodes) =
            ResponseS2CPacket.sendResponse(ResponseContent(LedgerPacketTypes.PURGE.id, code.code), player)

        override fun handle(payload: PurgeC2SPacket, context: PlayPayloadContext) {
            val player = context.player().orElse(null) as? ServerPlayer ?: return
            context.workHandler().execute { handle(payload, player) }
        }

        private fun handle(payload: PurgeC2SPacket, player: ServerPlayer) {
            if (!Permissions.check(player, "ledger.networking", CommandConsts.PERMISSION_LEVEL) ||
                !Permissions.check(player, "ledger.commands.purge", Ledger.config[SearchSpec.purgePermissionLevel])
            ) {
                respond(player, ResponseCodes.NO_PERMISSION)
                return
            }

            val source = player.createCommandSourceStack()
            val params = try {
                SearchParamArgument.get(payload.input, source)
            } catch (e: CommandSyntaxException) {
                source.sendFailure(ComponentUtils.fromMessage(e.rawMessage))
                respond(player, ResponseCodes.ERROR)
                return
            }

            respond(player, ResponseCodes.EXECUTING)
            Ledger.launch {
                try {
                    DatabaseManager.purgeActions(params)
                    respond(player, ResponseCodes.COMPLETED)
                } catch (e: Exception) {
                    logWarn("Purge requested by ${player.name.string} failed", e)
                    respond(player, ResponseCodes.ERROR)
                }
            }
        }
    }
}
