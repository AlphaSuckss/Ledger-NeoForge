package com.github.quiltservertools.ledger.compat.storage

import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.actionutils.ActionFactory
import com.github.quiltservertools.ledger.actionutils.LocationalInventory
import com.github.quiltservertools.ledger.config.CompatSpec
import com.github.quiltservertools.ledger.config.LedgerSettings
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.github.quiltservertools.ledger.utility.ItemData
import com.github.quiltservertools.ledger.utility.Sources
import com.github.quiltservertools.ledger.utility.guard
import com.github.quiltservertools.ledger.utility.saveTag
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import java.util.Optional
import java.util.UUID

object VirtualContainers {
    private class Session(
        val menu: AbstractContainerMenu,
        val level: ServerLevel,
        val pos: BlockPos?,
        val container: ResourceLocation
    ) {
        val changes = HashMap<ItemData, Int>()
        var beforeClick: Map<ItemData, Int>? = null
    }

    private val sessions = HashMap<UUID, Session>()
    private val lastClicked = HashMap<UUID, Pair<BlockPos, Long>>()

    fun register() {
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock::class.java) {
            guard("VirtualContainers") {
                if (!it.level.isClientSide) lastClicked[it.entity.uuid] = it.pos.immutable() to it.level.gameTime
            }
        }
        NeoForge.EVENT_BUS.addListener(PlayerContainerEvent.Open::class.java) { event ->
            guard("VirtualContainers") {
                val player = event.entity as? ServerPlayer ?: return@addListener
                try {
                    open(player, event.container)
                } catch (_: Exception) {
                }
            }
        }
        NeoForge.EVENT_BUS.addListener(PlayerContainerEvent.Close::class.java) { event ->
            guard("VirtualContainers") {
                val player = event.entity as? ServerPlayer ?: return@addListener
                lastClicked.remove(player.uuid)
                val session = sessions.remove(player.uuid) ?: return@addListener
                if (session.menu !== event.container) return@addListener
                try {
                    close(player, session)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun modOf(id: ResourceLocation?) = id?.namespace?.takeIf { it in LedgerSettings.virtualContainerMods }

    private fun open(player: ServerPlayer, menu: AbstractContainerMenu) {
        if (!LedgerSettings.flag(CompatSpec.virtualContainers)) return
        val menuId = try {
            BuiltInRegistries.MENU.getKey(menu.type)
        } catch (_: UnsupportedOperationException) {
            null
        }
        modOf(menuId) ?: return
        val level = player.level()

        val pos = menuBlockPos(menu) ?: lastClicked[player.uuid]?.let { (clicked, time) ->
            val blockId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(clicked).block)
            if (time >= level.gameTime - 1 && modOf(blockId) != null) clicked else null
        }
        val container = if (pos != null) {
            BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).block)
        } else {
            carriedStack(menu, player)?.let { BuiltInRegistries.ITEM.getKey(it.item) } ?: menuId!!
        }

        sessions[player.uuid] = Session(menu, level, pos, container)
    }

    private fun session(menu: AbstractContainerMenu, player: Player): Session? {
        if (player !is ServerPlayer) return null
        return sessions[player.uuid]?.takeIf { it.menu === menu }
    }

    @JvmStatic
    fun beforeClick(menu: AbstractContainerMenu, player: Player) {
        val session = session(menu, player) ?: return
        session.beforeClick = try {
            count(menu, player as ServerPlayer)
        } catch (_: Exception) {
            null
        }
    }

    @JvmStatic
    fun afterClick(menu: AbstractContainerMenu, player: Player) {
        val session = session(menu, player) ?: return
        val before = session.beforeClick ?: return
        session.beforeClick = null
        val after = try {
            count(menu, player as ServerPlayer)
        } catch (_: Exception) {
            return
        }
        for (key in before.keys + after.keys) {
            val change = (after[key] ?: 0) - (before[key] ?: 0)
            if (change != 0) session.changes.merge(key, change, Int::plus)
        }
    }

    private fun close(player: ServerPlayer, session: Session) {
        for ((data, change) in session.changes) {
            if (change == 0) continue
            val stack = ItemStack(BuiltInRegistries.ITEM.wrapAsHolder(data.item), 1, data.changes)
            if (stack.isEmpty) continue
            var left = kotlin.math.abs(change)
            while (left > 0) {
                val part = stack.copyWithCount(minOf(left, stack.maxStackSize))
                left -= part.count
                ActionQueueService.addToQueue(action(player, session, part, change > 0))
            }
        }
    }

    private fun action(player: ServerPlayer, session: Session, stack: ItemStack, insert: Boolean): ActionType {
        if (session.pos != null) {
            return if (insert) {
                ActionFactory.itemInsertAction(session.level, stack, session.pos, player)
            } else {
                ActionFactory.itemRemoveAction(session.level, stack, session.pos, player)
            }
        }
        val action = if (insert) VirtualItemInsertActionType() else VirtualItemRemoveActionType()
        action.pos = player.blockPosition()
        action.world = session.level.dimension().location()
        action.objectIdentifier = BuiltInRegistries.ITEM.getKey(stack.item)
        action.oldObjectIdentifier = session.container
        action.sourceName = Sources.PLAYER
        action.sourceProfile = player.gameProfile
        action.extraData = stack.saveTag(session.level.registryAccess()).toString()
        return action
    }

    private fun count(menu: AbstractContainerMenu, player: ServerPlayer): Map<ItemData, Int> {
        val counts = HashMap<ItemData, Int>()
        for (slot in menu.slots) {
            if (slot.container is Inventory || slot.container is LocationalInventory || !slot.mayPickup(player)) continue
            val stack = slot.item
            if (stack.isEmpty) continue
            val key = ItemData(stack.item, stack.componentsPatch)
            counts[key] = (counts[key] ?: 0) + stack.count
        }
        return counts
    }

    private fun menuBlockPos(menu: AbstractContainerMenu): BlockPos? = try {
        when (val value = menu.javaClass.getMethod("getBlockPosition").invoke(menu)) {
            is Optional<*> -> value.orElse(null) as? BlockPos
            is BlockPos -> value
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    private fun carriedStack(menu: AbstractContainerMenu, player: ServerPlayer): ItemStack? {
        try {
            val wrapper = menu.javaClass.getMethod("getStorageWrapper").invoke(menu)
            val stack = wrapper?.javaClass?.getMethod("getBackpack")?.invoke(wrapper) as? ItemStack
            if (stack != null && !stack.isEmpty) return stack
        } catch (_: Exception) {
        }
        return listOf(player.mainHandItem, player.offhandItem).firstOrNull {
            !it.isEmpty && modOf(BuiltInRegistries.ITEM.getKey(it.item)) != null
        }
    }
}
