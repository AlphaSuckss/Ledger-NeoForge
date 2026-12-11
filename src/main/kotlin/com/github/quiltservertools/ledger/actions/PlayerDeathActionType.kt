package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.literal
import net.minecraft.Util
import net.minecraft.commands.CommandSourceStack
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.TagParser
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent

class PlayerDeathActionType : AbstractActionType() {
    override val identifier = "player-death"

    override fun getTranslationType() = "entity"

    override fun getObjectMessage(source: CommandSourceStack): Component {
        val tag = extraData?.let { runCatching { TagParser.parseTag(it) }.getOrNull() } ?: CompoundTag()
        val name: Component = when {
            tag.contains(KILLER) -> tag.getString(KILLER).literal()
            tag.getBoolean(BY_ENTITY) -> Component.translatable(Util.makeDescriptionId(getTranslationType(), objectIdentifier))
            else -> objectIdentifier.path.literal()
        }
        val hover = Component.literal("")
        if (tag.contains(MESSAGE)) hover.append(tag.getString(MESSAGE)).append("\n")
        hover.append(tag.getString(CAUSE).ifEmpty { objectIdentifier.toString() })
        return Component.literal("").append(name).setStyle(TextColorPallet.secondaryVariant).withStyle {
            it.withHoverEvent(HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))
        }
    }

    companion object {
        const val CAUSE = "Cause"
        const val MESSAGE = "Message"
        const val KILLER = "Killer"
        const val BY_ENTITY = "ByEntity"
    }
}
