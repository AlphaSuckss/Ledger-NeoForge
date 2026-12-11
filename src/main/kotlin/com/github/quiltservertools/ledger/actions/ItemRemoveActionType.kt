package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.actionutils.Preview
import com.github.quiltservertools.ledger.utility.Sources
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

class ItemRemoveActionType : ItemChangeActionType() {
    override val identifier: String = "item-remove"

    private val spilled get() = sourceName == Sources.BROKE

    override fun previewRollback(preview: Preview, player: ServerPlayer) {
        if (!spilled) previewItemChange(preview, player, true)
    }

    override fun previewRestore(preview: Preview, player: ServerPlayer) {
        if (!spilled) previewItemChange(preview, player, false)
    }

    override fun rollback(server: MinecraftServer): Boolean = spilled || addItem(server)

    override fun restore(server: MinecraftServer): Boolean = spilled || removeMatchingItem(server)
}
