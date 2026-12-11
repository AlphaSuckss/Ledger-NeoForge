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
import com.github.quiltservertools.ledger.utility.MessageUtils
import com.github.quiltservertools.ledger.utility.TextColorPallet
import kotlinx.coroutines.launch
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.handling.IPlayPayloadHandler
import net.neoforged.neoforge.network.handling.PlayPayloadContext

data class SearchC2SPacket(val args: String, val pages: Int) : CustomPacketPayload {

    override fun write(buf: FriendlyByteBuf) {
        buf.writeUtf(args)
        buf.writeInt(pages)
    }

    override fun id() = ID

    companion object : IPlayPayloadHandler<SearchC2SPacket> {
        val ID: ResourceLocation = LedgerPacketTypes.SEARCH.id
        val READER = FriendlyByteBuf.Reader { SearchC2SPacket(it.readUtf(), it.readInt()) }

        override fun handle(payload: SearchC2SPacket, context: PlayPayloadContext) {
            val player = context.player().orElse(null) as? ServerPlayer ?: return
            context.workHandler().execute { handle(payload, player) }
        }

        private fun handle(payload: SearchC2SPacket, player: ServerPlayer) {
            if (!Permissions.check(player, "ledger.networking", CommandConsts.PERMISSION_LEVEL) ||
                !Permissions.check(player, "ledger.commands.search", CommandConsts.PERMISSION_LEVEL)
            ) {
                ResponseS2CPacket.sendResponse(
                    ResponseContent(
                        LedgerPacketTypes.SEARCH.id,
                        ResponseCodes.NO_PERMISSION.code
                    ),
                    player
                )
                return
            }

            val source = player.createCommandSourceStack()

            val params = SearchParamArgument.get(payload.args, source)

            ResponseS2CPacket.sendResponse(
                ResponseContent(LedgerPacketTypes.SEARCH.id, ResponseCodes.EXECUTING.code),
                player
            )

            Ledger.launch {
                Ledger.searchCache[source.textName] = params

                MessageUtils.warnBusy(source)
                val results = DatabaseManager.searchActions(params, 1)

                if (payload.pages > 0) {
                    MessageUtils.sendSearchResults(
                        source,
                        results,
                        Component.translatable(
                            "text.ledger.header.search"
                        ).setStyle(TextColorPallet.primary)
                    )
                }

                ResponseS2CPacket.sendResponse(
                    ResponseContent(
                        LedgerPacketTypes.SEARCH.id,
                        ResponseCodes.COMPLETED.code
                    ),
                    player
                )
            }
        }
    }
}
