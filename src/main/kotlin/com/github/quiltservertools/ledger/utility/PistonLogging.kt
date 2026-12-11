package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.piston.PistonBaseBlock
import net.minecraft.world.level.block.piston.PistonHeadBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.PistonType

object PistonLogging {
    @JvmStatic
    fun logMove(
        level: Level,
        pistonPos: BlockPos,
        facing: Direction,
        extending: Boolean,
        sticky: Boolean,
        toPush: List<BlockPos>,
        toDestroy: List<BlockPos>
    ) {
        val moveDirection = if (extending) facing else facing.opposite
        val oldStates = LinkedHashMap<BlockPos, BlockState>()
        val newStates = HashMap<BlockPos, BlockState>()
        val air = Blocks.AIR.defaultBlockState()

        fun track(pos: BlockPos): BlockState = oldStates.getOrPut(pos.immutable()) { level.getBlockState(pos) }

        for (pos in toDestroy) {
            val state = track(pos)
            newStates[pos.immutable()] = air
            val otherPos = MultiBlockLogging.otherPartPos(state, pos) ?: continue
            if (otherPos !in toPush && level.getBlockState(otherPos).`is`(state.block)) {
                track(otherPos)
                newStates[otherPos] = air
            }
        }
        for (pos in toPush) {
            track(pos)
            newStates.putIfAbsent(pos.immutable(), air)
        }
        for (pos in toPush) {
            val destination = pos.relative(moveDirection)
            track(destination)
            newStates[destination] = oldStates.getValue(pos.immutable())
        }
        if (extending) {
            val headPos = pistonPos.relative(facing)
            track(headPos)
            newStates[headPos] = Blocks.PISTON_HEAD.defaultBlockState()
                .setValue(PistonHeadBlock.FACING, facing)
                .setValue(PistonHeadBlock.TYPE, if (sticky) PistonType.STICKY else PistonType.DEFAULT)

            val baseState = track(pistonPos)
            if (baseState.hasProperty(PistonBaseBlock.EXTENDED)) {
                newStates[pistonPos.immutable()] = baseState.setValue(PistonBaseBlock.EXTENDED, true)
            }
        }

        val actor = LoggingContext.findRedstoneActor(level, pistonPos)
        for ((pos, oldState) in oldStates) {
            val newState = newStates[pos] ?: continue
            if (oldState == newState) continue
            val blockEntity = if (oldState.hasBlockEntity()) {
                level.getBlockEntity(pos) ?: MultiBlockLogging.freshBlockEntity(pos, oldState)
            } else {
                null
            }
            BlockChangeCallback.EVENT.invoker().changeBlock(
                level,
                pos,
                oldState,
                newState,
                blockEntity,
                null,
                Sources.PISTON,
                actor
            )
        }
    }
}
