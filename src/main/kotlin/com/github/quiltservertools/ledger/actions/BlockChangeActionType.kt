package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.actionutils.Preview
import com.github.quiltservertools.ledger.logWarn
import com.github.quiltservertools.ledger.utility.NbtUtils
import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.getWorld
import com.github.quiltservertools.ledger.utility.literal
import net.minecraft.Util
import net.minecraft.commands.CommandSourceStack
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.TagParser
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState

open class BlockChangeActionType : AbstractActionType() {
    override val identifier = "block-change"

    override fun rollback(server: MinecraftServer): Boolean {
        val world = server.getWorld(world)
        world?.setBlockAndUpdate(pos, oldBlockState())
        world?.getBlockEntity(pos)?.loadWithComponents(TagParser.parseTag(extraData), server.registryAccess())
        world?.chunkSource?.blockChanged(pos)

        return true
    }

    override fun previewRollback(preview: Preview, player: ServerPlayer) {
        if (player.level().dimension().location() == world) {
            player.connection.send(ClientboundBlockUpdatePacket(pos, oldBlockState()))
            preview.positions.add(pos)
        }
    }

    override fun restore(server: MinecraftServer): Boolean {
        val world = server.getWorld(world)

        world?.setBlockAndUpdate(pos, newBlockState())

        return true
    }

    override fun previewRestore(preview: Preview, player: ServerPlayer) {
        if (player.level().dimension().location() == world) {
            player.connection.send(ClientboundBlockUpdatePacket(pos, newBlockState()))
            preview.positions.add(pos)
        }
    }

    override fun getTranslationType() = "block"

    override fun getObjectMessage(source: CommandSourceStack): Component {
        val text = Component.literal("")
        text.append(
            Component.translatable(
            Util.makeDescriptionId(
                this.getTranslationType(),
                oldObjectIdentifier
            )
        ).setStyle(TextColorPallet.secondaryVariant).withStyle {
            it.withHoverEvent(
                HoverEvent(
                    HoverEvent.Action.SHOW_TEXT,
                    oldObjectIdentifier.toString().literal()
                )
            )
        }
        )
        if (oldObjectIdentifier != objectIdentifier) {
            text.append(" → ".literal())
            text.append(
                Component.translatable(
                    Util.makeDescriptionId(
                        this.getTranslationType(),
                        objectIdentifier
                    )
                ).setStyle(TextColorPallet.secondaryVariant).withStyle {
                    it.withHoverEvent(
                        HoverEvent(
                            HoverEvent.Action.SHOW_TEXT,
                            objectIdentifier.toString().literal()
                        )
                    )
                }
            )
        }
        return text
    }

    fun oldBlockState() = checkForBlockState(
        oldObjectIdentifier,
        oldObjectState?.let {
        NbtUtils.blockStateFromProperties(
            TagParser.parseTag(it),
            oldObjectIdentifier
        )
    }
    )

    fun newBlockState() = checkForBlockState(
        objectIdentifier,
        objectState?.let {
        NbtUtils.blockStateFromProperties(
            TagParser.parseTag(it),
            objectIdentifier
        )
    }
    )

    private fun checkForBlockState(identifier: ResourceLocation, checkState: BlockState?): BlockState {
        val block = BuiltInRegistries.BLOCK.getOptional(identifier)
        if (block.isEmpty) {
            logWarn("Unknown block $identifier")
            return Blocks.AIR.defaultBlockState()
        }

        var state = block.get().defaultBlockState()
        if (checkState != null) state = checkState

        return state
    }
}
