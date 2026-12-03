package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.UUID
import com.github.quiltservertools.ledger.utility.getWorld
import com.github.quiltservertools.ledger.utility.literal
import com.mojang.brigadier.exceptions.CommandSyntaxException
import net.minecraft.Util
import net.minecraft.commands.CommandSourceStack
import net.minecraft.core.RegistryAccess
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.TagParser
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.HangingEntity
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemNameBlockItem
import net.minecraft.world.item.ItemStack

class EntityChangeActionType : AbstractActionType() {
    override val identifier = "entity-change"

    override fun getTranslationType(): String {
        val item = getStack(RegistryAccess.EMPTY).item
        return if (item is BlockItem && item !is ItemNameBlockItem) {
            "block"
        } else {
            "item"
        }
    }

    private fun getStack(registryManager: RegistryAccess): ItemStack {
        if (extraData == null) return ItemStack.EMPTY
        try {
            val itemTag = TagParser.parseTag(extraData)
            return ItemStack.parse(registryManager, itemTag).orElse(ItemStack.EMPTY)
        } catch (_: CommandSyntaxException) {
            // In an earlier version of ledger extraData only stored the item id
            val item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(extraData))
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
                    HoverEvent(
                        HoverEvent.Action.SHOW_TEXT,
                        objectIdentifier.toString().literal()
                    )
                )
            }
        )

        val stack = getStack(source.registryAccess())
        if (!stack.isEmpty) {
            text.append(Component.literal(" ").append(Component.translatable("text.ledger.action_message.with")).append(" "))
            text.append(
                Component.translatable(
                    stack.descriptionId
                ).setStyle(TextColorPallet.secondaryVariant).withStyle {
                    it.withHoverEvent(
                        HoverEvent(
                            HoverEvent.Action.SHOW_ITEM,
                            HoverEvent.ItemStackInfo(stack)
                        )
                    )
                }
            )
        }
        return text
    }

    override fun rollback(server: MinecraftServer): Boolean {
        val world = server.getWorld(world)

        val oldEntity = TagParser.parseTag(oldObjectState)
        val uuid = oldEntity!!.getUUID(UUID) ?: return false
        val entity = world?.getEntity(uuid)

        if (entity != null) {
            if (entity is ItemFrame) {
                entity.setItem(ItemStack.EMPTY)
            }
            when (entity) {
                is LivingEntity -> entity.readAdditionalSaveData(oldEntity)
                is HangingEntity -> entity.readAdditionalSaveData(oldEntity)
            }
            return true
        }
        return false
    }

    override fun restore(server: MinecraftServer): Boolean {
        val world = server.getWorld(world)
        val newEntity = TagParser.parseTag(objectState)
        val uuid = newEntity!!.getUUID(UUID) ?: return false
        val entity = world?.getEntity(uuid)

        if (entity != null) {
            if (entity is ItemFrame) {
                entity.setItem(ItemStack.EMPTY)
            }
            when (entity) {
                is LivingEntity -> entity.readAdditionalSaveData(newEntity)
                is HangingEntity -> entity.readAdditionalSaveData(newEntity)
            }
            return true
        }
        return false
    }
}
