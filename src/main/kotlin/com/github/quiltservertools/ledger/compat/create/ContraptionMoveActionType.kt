package com.github.quiltservertools.ledger.compat.create

import com.github.quiltservertools.ledger.actionutils.Preview
import com.github.quiltservertools.ledger.actions.BlockChangeActionType
import com.github.quiltservertools.ledger.utility.TextColorPallet
import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

class ContraptionMoveActionType : BlockChangeActionType() {
    override val identifier = IDENTIFIER

    override fun rollback(server: MinecraftServer) = false

    override fun restore(server: MinecraftServer) = false

    override fun previewRollback(preview: Preview, player: ServerPlayer) = Unit

    override fun previewRestore(preview: Preview, player: ServerPlayer) = Unit

    override fun getObjectMessage(source: CommandSourceStack): Component = super.getObjectMessage(source).copy()
        .append(" ")
        .append(
            Component.translatable("text.ledger.action_message.contraption")
                .setStyle(TextColorPallet.secondaryVariant)
                .withStyle {
                    it.withHoverEvent(
                        HoverEvent(
                            HoverEvent.Action.SHOW_TEXT,
                            Component.translatable("text.ledger.action_message.contraption.hover")
                        )
                    )
                }
        )

    companion object {
        const val IDENTIFIER = "contraption-move"
    }
}
