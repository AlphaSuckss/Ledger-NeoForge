package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback
import com.github.quiltservertools.ledger.callbacks.BlockPlaceCallback
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BedPart
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf

object MultiBlockLogging {
    @JvmStatic
    fun otherPartPos(state: BlockState, pos: BlockPos): BlockPos? {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            val half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)
            return if (half == DoubleBlockHalf.LOWER) pos.above() else pos.below()
        }
        if (state.hasProperty(BlockStateProperties.BED_PART) && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            val facing: Direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING)
            val part = state.getValue(BlockStateProperties.BED_PART)
            return if (part == BedPart.FOOT) pos.relative(facing) else pos.relative(facing.opposite)
        }
        return null
    }

    @JvmStatic
    fun otherPartState(state: BlockState): BlockState? {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            val half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)
            val other = if (half == DoubleBlockHalf.LOWER) DoubleBlockHalf.UPPER else DoubleBlockHalf.LOWER
            return state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, other)
        }
        if (state.hasProperty(BlockStateProperties.BED_PART)) {
            val part = state.getValue(BlockStateProperties.BED_PART)
            val other = if (part == BedPart.FOOT) BedPart.HEAD else BedPart.FOOT
            return state.setValue(BlockStateProperties.BED_PART, other)
        }
        return null
    }

    @JvmStatic
    fun logPlacedPart(world: Level, pos: BlockPos, state: BlockState, source: String, player: Player?) {
        if (world.isClientSide || !LoggingContext.multiBlocks()) return
        val otherPos = otherPartPos(state, pos) ?: return
        val otherState = world.getBlockState(otherPos)
        if (!otherState.`is`(state.block)) return
        BlockPlaceCallback.EVENT.invoker().place(world, otherPos, otherState, world.getBlockEntity(otherPos), source, player)
    }

    @JvmStatic
    fun logBrokenPart(world: Level, pos: BlockPos, state: BlockState, source: String, player: Player?) {
        if (world.isClientSide || !LoggingContext.multiBlocks()) return
        val otherPos = otherPartPos(state, pos) ?: return
        val otherState = otherPartState(state) ?: return
        if (world.getBlockState(otherPos).`is`(state.block)) return
        BlockBreakCallback.EVENT.invoker().breakBlock(world, otherPos, otherState, freshBlockEntity(otherPos, otherState), source, player)
    }

    @JvmStatic
    fun freshBlockEntity(pos: BlockPos, state: BlockState): BlockEntity? =
        (state.block as? EntityBlock)?.newBlockEntity(pos, state)
}
