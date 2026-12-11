package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.utility.TextLogging
import com.github.quiltservertools.ledger.utility.getWorld
import net.minecraft.commands.CommandSourceStack
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.TagParser
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer

class SignEditActionType : BlockChangeActionType() {
    override val identifier = "sign-edit"

    private fun textData(key: String): CompoundTag? {
        val tag = extraData?.let { runCatching { TagParser.parseTag(it) }.getOrNull() } ?: return null
        return if (tag.contains(key)) tag.getCompound(key) else null
    }

    private fun applyText(server: MinecraftServer, key: String): Boolean {
        val world = server.getWorld(world) ?: return false
        val tag = textData(key) ?: return false
        val state = oldBlockState()
        if (!world.getBlockState(pos).`is`(state.block)) {
            world.setBlockAndUpdate(pos, state)
        }
        val blockEntity = world.getBlockEntity(pos) ?: return false
        blockEntity.loadWithComponents(tag, server.registryAccess())
        blockEntity.setChanged()
        world.chunkSource.blockChanged(pos)

        return true
    }

    override fun rollback(server: MinecraftServer) = applyText(server, OLD_TEXT)

    override fun restore(server: MinecraftServer) = applyText(server, NEW_TEXT)

    override fun getObjectMessage(source: CommandSourceStack): Component {
        val registries = source.server.registryAccess()
        return Component.translatable(
            "text.ledger.sign.changed",
            TextLogging.signSummary(textData(OLD_TEXT), registries),
            TextLogging.signSummary(textData(NEW_TEXT), registries)
        )
    }

    companion object {
        const val OLD_TEXT = "old"
        const val NEW_TEXT = "new"
    }
}
