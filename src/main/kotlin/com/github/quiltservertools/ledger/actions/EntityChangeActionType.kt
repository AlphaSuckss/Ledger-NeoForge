package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.mixin.entities.EntityDataInvoker
import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.UUID
import com.github.quiltservertools.ledger.utility.getUuidOrNull
import com.github.quiltservertools.ledger.utility.getWorld
import com.github.quiltservertools.ledger.utility.literal
import com.github.quiltservertools.ledger.utility.parseItemStack
import com.github.quiltservertools.ledger.utility.readValues
import com.mojang.brigadier.exceptions.CommandSyntaxException
import net.minecraft.util.Util
import net.minecraft.commands.CommandSourceStack
import net.minecraft.core.RegistryAccess
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.TagParser
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.HangingEntity
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate

class EntityChangeActionType : AbstractActionType() {
    override val identifier = "entity-change"

    override fun getTranslationType(): String {
        val item = getStack(RegistryAccess.EMPTY).item
        return if (item is BlockItem && item.descriptionId.startsWith("block.")) {
            "block"
        } else {
            "item"
        }
    }

    private fun getStack(registryManager: RegistryAccess): ItemStack {
        val data = extraData ?: return ItemStack.EMPTY
        try {
            val itemTag = TagParser.parseCompoundFully(data)
            return parseItemStack(registryManager, itemTag)
        } catch (_: CommandSyntaxException) {
            val item = BuiltInRegistries.ITEM.getValue(Identifier.parse(data))
            return item.defaultInstance
        }
    }

    override fun getObjectMessage(source: CommandSourceStack): Component {
        val text = Component.literal("")
        text.append(
            Component.translatable(
                Util.makeDescriptionId(
                    "entity",
                    objectIdentifier
                )
            ).setStyle(TextColorPallet.secondaryVariant).withStyle {
                it.withHoverEvent(
                    HoverEvent.ShowText(objectIdentifier.toString().literal()
                    )
                )
            }
        )

        val stack = getStack(source.registryAccess())
        if (!stack.isEmpty) {
            text.append(Component.literal(" ").append(Component.translatable("text.ledger.action_message.with")).append(" "))
            text.append(
                Component.translatable(
                    stack.item.descriptionId
                ).setStyle(TextColorPallet.secondaryVariant).withStyle {
                    it.withHoverEvent(
                        HoverEvent.ShowItem(ItemStackTemplate(stack.item, stack.componentsPatch))
                    )
                }
            )
        }
        return text
    }

    override fun rollback(server: MinecraftServer): Boolean {
        val world = server.getWorld(world)

        val oldEntity = TagParser.parseCompoundFully(oldObjectState ?: return false)
        val uuid = oldEntity.getUuidOrNull(UUID) ?: return false
        val entity = world?.getEntity(uuid)

        if (entity != null) {
            if (entity is ItemFrame) {
                entity.setItem(ItemStack.EMPTY)
            }
            readValues("ledger:rollback:entity-change@$pos", server.registryAccess(), oldEntity) {
                if (entity is LivingEntity || entity is HangingEntity) {
                    (entity as EntityDataInvoker).`ledger$readAdditionalSaveData`(it)
                }
            }
            return true
        }
        return false
    }

    override fun restore(server: MinecraftServer): Boolean {
        val world = server.getWorld(world)
        val newEntity = TagParser.parseCompoundFully(objectState ?: return false)
        val uuid = newEntity.getUuidOrNull(UUID) ?: return false
        val entity = world?.getEntity(uuid)

        if (entity != null) {
            if (entity is ItemFrame) {
                entity.setItem(ItemStack.EMPTY)
            }
            readValues("ledger:restore:entity-change@$pos", server.registryAccess(), newEntity) {
                if (entity is LivingEntity || entity is HangingEntity) {
                    (entity as EntityDataInvoker).`ledger$readAdditionalSaveData`(it)
                }
            }
            return true
        }
        return false
    }
}
