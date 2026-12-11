package com.github.quiltservertools.ledger.compat.tensura

import com.github.quiltservertools.ledger.actions.AbstractActionType
import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.literal
import net.minecraft.Util
import net.minecraft.commands.CommandSourceStack
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent

class TensuraActionType : AbstractActionType() {
    override val identifier = "tensura"

    override fun getTranslationType() = "entity"

    private val kind get() = extraData?.substringBefore(SEPARATOR).orEmpty()
    private val detail get() = extraData?.substringAfter(SEPARATOR, "").orEmpty()

    override fun getActionMessage(): Component = Component.translatable("text.ledger.action.tensura.$kind")
        .withStyle {
            it.withHoverEvent(HoverEvent(HoverEvent.Action.SHOW_TEXT, "$identifier $kind".literal()))
        }

    override fun getObjectMessage(source: CommandSourceStack): Component {
        val name = if (BuiltInRegistries.ENTITY_TYPE.containsKey(objectIdentifier)) {
            Component.translatable(Util.makeDescriptionId("entity", objectIdentifier))
        } else {
            objectIdentifier.toString().literal()
        }
        val text = name.copy().setStyle(TextColorPallet.secondaryVariant).withStyle {
            it.withHoverEvent(HoverEvent(HoverEvent.Action.SHOW_TEXT, objectIdentifier.toString().literal()))
        }
        if (detail.isNotEmpty()) {
            text.append(" ($detail)".literal().setStyle(TextColorPallet.light))
        }
        return text
    }

    companion object {
        const val SEPARATOR = "|"
    }
}
