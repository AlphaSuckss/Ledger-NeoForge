package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.actionutils.ActionFactory
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.llamalad7.mixinextras.sugar.ref.LocalRef
import net.minecraft.commands.CommandSourceStack
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState

object CommandBlockLogging {
    @JvmStatic
    fun copy(level: Level, blockEntity: Any?): BlockEntity? {
        if (blockEntity !is BlockEntity) return null
        return try {
            val registries = level.registryAccess()
            BlockEntity.loadStatic(
                blockEntity.blockPos,
                blockEntity.blockState,
                blockEntity.saveWithFullMetadata(registries),
                registries
            )
        } catch (_: Exception) {
            null
        }
    }

    @JvmStatic
    fun tag(level: Level, blockEntity: Any?): CompoundTag? {
        if (blockEntity !is BlockEntity) return null
        return try {
            blockEntity.saveWithoutMetadata(level.registryAccess())
        } catch (_: Exception) {
            null
        }
    }

    @JvmStatic
    fun log(
        level: Level,
        pos: BlockPos,
        oldState: BlockState?,
        oldTag: CompoundTag?,
        newState: BlockState,
        source: CommandSourceStack
    ) {
        val player = source.entity as? Player
        val at = pos.immutable()
        if (oldState != null && !oldState.isAir) {
            val action = if (player != null) {
                ActionFactory.blockBreakAction(level, at, oldState, player, null, Sources.COMMAND)
            } else {
                ActionFactory.blockBreakAction(level, at, oldState, Sources.COMMAND)
            }
            if (oldTag != null) action.extraData = oldTag.toString()
            ActionQueueService.addToQueue(action)
        }
        if (!newState.isAir) {
            val action = if (player != null) {
                ActionFactory.blockPlaceAction(level, at, newState, player, null, Sources.COMMAND)
            } else {
                ActionFactory.blockPlaceAction(level, at, newState, Sources.COMMAND)
            }
            ActionQueueService.addToQueue(action)
        }
    }

    @JvmStatic
    fun logDestroyed(
        level: Level,
        pos: BlockPos,
        oldState: LocalRef<BlockState?>,
        oldTag: LocalRef<CompoundTag?>,
        source: CommandSourceStack
    ) {
        val before = oldState.get() ?: return
        val now = level.getBlockState(pos)
        if (now == before) return
        log(level, pos, before, oldTag.get(), now, source)
        oldState.set(now)
        oldTag.set(null)
    }
}
