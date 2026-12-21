package com.github.quiltservertools.ledger.platform

import com.github.quiltservertools.ledger.callbacks.Event
import com.github.quiltservertools.ledger.callbacks.EventFactory
import com.github.quiltservertools.ledger.utility.guard
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState

fun interface PlayerBlockBreakCallback {
    fun afterBlockBreak(world: Level, player: Player, pos: BlockPos, state: BlockState, blockEntity: BlockEntity?)

    companion object {
        @JvmField
        val AFTER: Event<PlayerBlockBreakCallback> =
            EventFactory.createArrayBacked(PlayerBlockBreakCallback::class.java) { listeners ->
                PlayerBlockBreakCallback { world, player, pos, state, blockEntity ->
                    for (listener in listeners) {
                        guard("PlayerBlockBreakCallback") {
                            listener.afterBlockBreak(world, player, pos, state, blockEntity)
                        }
                    }
                }
            }
    }
}
