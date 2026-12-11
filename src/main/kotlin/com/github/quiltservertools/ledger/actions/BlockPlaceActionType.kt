package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.getWorld
import com.github.quiltservertools.ledger.utility.literal
import com.github.quiltservertools.ledger.utility.readValues
import net.minecraft.util.Util
import net.minecraft.commands.CommandSourceStack
import net.minecraft.nbt.TagParser
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.server.MinecraftServer

class BlockPlaceActionType : BlockChangeActionType() {
    override val identifier = "block-place"

    override fun rollback(server: MinecraftServer): Boolean {
        val world = server.getWorld(world) ?: return false
        replaceBlock(world, oldBlockState())

        return true
    }

    override fun restore(server: MinecraftServer): Boolean {
        val world = server.getWorld(world) ?: return false

        val state = newBlockState()
        replaceBlock(world, state)
        val data = extraData
        if (state.hasBlockEntity() && !data.isNullOrEmpty()) {
            world?.getBlockEntity(pos)?.let { be -> readValues("ledger:restore:block@$pos", server.registryAccess(), TagParser.parseCompoundFully(data)) { be.loadWithComponents(it) } }
        }

        return true
    }

    override fun getObjectMessage(source: CommandSourceStack): Component = Component.translatable(
        Util.makeDescriptionId(
            this.getTranslationType(),
            objectIdentifier
        )
    ).setStyle(TextColorPallet.secondaryVariant).withStyle {
        it.withHoverEvent(
            HoverEvent.ShowText(objectIdentifier.toString().literal()
            )
        )
    }
}
