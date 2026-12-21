package com.github.quiltservertools.ledger.listeners

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.actionutils.ActionFactory
import com.github.quiltservertools.ledger.callbacks.ItemInsertCallback
import com.github.quiltservertools.ledger.callbacks.ItemRemoveCallback
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.github.quiltservertools.ledger.database.DatabaseManager
import com.github.quiltservertools.ledger.utility.LoggingContext
import kotlinx.coroutines.launch
import com.github.quiltservertools.ledger.utility.guard
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.level.LevelEvent

fun registerWorldEventListeners() {
    ItemInsertCallback.EVENT.register(::onItemInsert)
    ItemRemoveCallback.EVENT.register(::onItemRemove)
    NeoForge.EVENT_BUS.addListener(LevelEvent.Load::class.java) { event ->
        guard("WorldEventListener") {
            (event.level as? ServerLevel)?.let { onWorldLoad(it) }
        }
    }
}

fun onWorldLoad(world: ServerLevel) {
    Ledger.launch {
        DatabaseManager.registerWorld(world.dimension().identifier())
    }
}

private fun onItemRemove(
    stack: ItemStack,
    pos: BlockPos,
    world: ServerLevel,
    source: String,
    player: ServerPlayer?
) {
    if (LoggingContext.isBlockEntityBlacklisted(world, pos)) return
    if (player != null) {
        ActionQueueService.addToQueue(
            ActionFactory.itemRemoveAction(world, stack, pos, player, source)
        )
    } else {
        ActionQueueService.addToQueue(
            ActionFactory.itemRemoveAction(world, stack, pos, source)
        )
    }
}

private fun onItemInsert(
    stack: ItemStack,
    pos: BlockPos,
    world: ServerLevel,
    source: String,
    player: ServerPlayer?
) {
    if (LoggingContext.isBlockEntityBlacklisted(world, pos)) return
    if (player != null) {
        ActionQueueService.addToQueue(
            ActionFactory.itemInsertAction(world, stack, pos, player, source)
        )
    } else {
        ActionQueueService.addToQueue(
            ActionFactory.itemInsertAction(world, stack, pos, source)
        )
    }
}
