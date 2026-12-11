package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback
import net.minecraft.core.BlockPos
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties

object OpenableLogging {
    @JvmStatic
    fun logRedstone(level: Level, pos: BlockPos, newState: BlockState) {
        if (level.isClientSide) return
        val oldState = level.getBlockState(pos)
        if (!oldState.hasProperty(BlockStateProperties.OPEN) || !newState.hasProperty(BlockStateProperties.OPEN)) return
        if (oldState.getValue(BlockStateProperties.OPEN) == newState.getValue(BlockStateProperties.OPEN)) return
        BlockChangeCallback.EVENT.invoker().changeBlock(
            level,
            pos.immutable(),
            oldState,
            newState,
            null,
            null,
            Sources.REDSTONE,
            LoggingContext.findRedstoneActor(level, pos)
        )
    }
}
