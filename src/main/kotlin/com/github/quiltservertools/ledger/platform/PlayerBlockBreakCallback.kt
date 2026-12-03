package com.github.quiltservertools.ledger.platform

import com.github.quiltservertools.ledger.callbacks.Event
import com.github.quiltservertools.ledger.callbacks.EventFactory
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState

/**
 * Called after a player has broken a block, like Fabric API's `PlayerBlockBreakEvents.AFTER`.
 * NeoForge's `BlockEvent.BreakEvent` fires before the block is removed and can still be cancelled,
 * so `ServerPlayerGameModeMixin` fires this once the block is really gone.
 *
 * [state] and [blockEntity] are the block as it was before it was broken.
 */
fun interface PlayerBlockBreakCallback {
    fun afterBlockBreak(world: Level, player: Player, pos: BlockPos, state: BlockState, blockEntity: BlockEntity?)

    companion object {
        @JvmField
        val AFTER: Event<PlayerBlockBreakCallback> =
            EventFactory.createArrayBacked(PlayerBlockBreakCallback::class.java) { listeners ->
                PlayerBlockBreakCallback { world, player, pos, state, blockEntity ->
                    for (listener in listeners) {
                        listener.afterBlockBreak(world, player, pos, state, blockEntity)
                    }
                }
            }
    }
}
