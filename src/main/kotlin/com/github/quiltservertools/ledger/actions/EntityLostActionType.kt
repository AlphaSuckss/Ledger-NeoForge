package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.literal
import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.Component
import java.util.UUID

class EntityLostActionType : EntityKillActionType() {
    override val identifier = "entity-lost"

    override fun getObjectMessage(source: CommandSourceStack): Component {
        val text = Component.literal("").append(super.getObjectMessage(source))
        val owner = objectState?.let { runCatching { UUID.fromString(it) }.getOrNull() } ?: return text
        val name = source.server.services().nameToIdCache().get(owner).orElse(null)?.name ?: owner.toString()
        text.append(" ".literal())
        text.append(
            Component.translatable("text.ledger.action_message.owner", name.literal().setStyle(TextColorPallet.secondary))
                .setStyle(TextColorPallet.light)
        )
        return text
    }
}
