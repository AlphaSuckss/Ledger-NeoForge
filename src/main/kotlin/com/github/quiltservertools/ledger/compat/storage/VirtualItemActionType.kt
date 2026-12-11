package com.github.quiltservertools.ledger.compat.storage

import com.github.quiltservertools.ledger.actions.ItemChangeActionType
import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.literal
import net.minecraft.commands.CommandSourceStack
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.server.MinecraftServer

abstract class VirtualItemActionType : ItemChangeActionType() {
    override fun rollback(server: MinecraftServer) = false

    override fun restore(server: MinecraftServer) = false

    override fun getObjectMessage(source: CommandSourceStack): Component {
        val container = BuiltInRegistries.ITEM.getOptional(oldObjectIdentifier)
            .map { Component.translatable(it.descriptionId) }
            .orElse(oldObjectIdentifier.toString().literal())
        return super.getObjectMessage(source).copy()
            .append(" ".literal())
            .append(
                Component.translatable("text.ledger.action_message.virtual", container)
                    .setStyle(TextColorPallet.secondaryVariant)
                    .withStyle {
                        it.withHoverEvent(
                            HoverEvent(
                                HoverEvent.Action.SHOW_TEXT,
                                Component.translatable("text.ledger.action_message.not_rollbackable")
                            )
                        )
                    }
            )
    }
}

class VirtualItemInsertActionType : VirtualItemActionType() {
    override val identifier = "virtual-insert"
}

class VirtualItemRemoveActionType : VirtualItemActionType() {
    override val identifier = "virtual-remove"
}
