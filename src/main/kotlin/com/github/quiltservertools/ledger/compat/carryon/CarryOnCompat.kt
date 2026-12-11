package com.github.quiltservertools.ledger.compat.carryon

import com.github.quiltservertools.ledger.actionutils.ActionFactory
import com.github.quiltservertools.ledger.compat.Compat
import com.github.quiltservertools.ledger.config.CompatSpec
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.github.quiltservertools.ledger.utility.saveTag
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState

object CarryOnCompat {
    const val SOURCE = "carryon"

    class BlockSnapshot(val state: BlockState, val nbt: String?)

    class EntitySnapshot(val entity: Entity, val pos: BlockPos, val tag: CompoundTag)

    private fun enabled() = Compat.enabled(Compat.CARRY_ON, CompatSpec.carryOn)

    @JvmStatic
    fun snapshotBlock(level: Level, pos: BlockPos): Any? {
        if (level.isClientSide || !enabled()) return null
        val nbt = level.getBlockEntity(pos)?.saveWithoutMetadata(level.registryAccess())?.toString()
        return BlockSnapshot(level.getBlockState(pos), nbt)
    }

    @JvmStatic
    fun onBlockPickedUp(player: ServerPlayer, level: Level, pos: BlockPos, snapshot: Any?) {
        val before = snapshot as? BlockSnapshot ?: return
        if (before.state.isAir) return
        val action = ActionFactory.blockBreakAction(level, pos, before.state, player, null, SOURCE)
        action.extraData = before.nbt
        ActionQueueService.addToQueue(action)
    }

    @JvmStatic
    fun onBlockPlaced(player: ServerPlayer, level: Level, pos: BlockPos?) {
        if (pos == null || level.isClientSide || !enabled()) return
        val state = level.getBlockState(pos)
        if (state.isAir) return
        ActionQueueService.addToQueue(
            ActionFactory.blockPlaceAction(level, pos, state, player, level.getBlockEntity(pos), SOURCE)
        )
    }

    @JvmStatic
    fun snapshotEntity(entity: Entity): Any? {
        if (entity.level().isClientSide || entity is Player || !enabled()) return null
        return EntitySnapshot(entity, entity.blockPosition(), entity.saveTag())
    }

    @JvmStatic
    fun onEntityPickedUp(player: ServerPlayer, snapshot: Any?) {
        val before = snapshot as? EntitySnapshot ?: return
        val action = CarryOnPickupActionType()
        fill(action, before.entity, before.pos, before.tag, player)
        ActionQueueService.addToQueue(action)
    }

    @JvmStatic
    fun onEntityPlaced(player: ServerPlayer, entity: Entity?) {
        if (entity == null || entity is Player || entity.level().isClientSide || !enabled()) return
        val action = CarryOnPlaceActionType()
        fill(action, entity, entity.blockPosition(), entity.saveTag(), player)
        ActionQueueService.addToQueue(action)
    }

    private fun fill(action: CarriedEntityActionType, entity: Entity, pos: BlockPos, tag: CompoundTag, player: ServerPlayer) {
        action.pos = pos
        action.world = entity.level().dimension().identifier()
        action.objectIdentifier = BuiltInRegistries.ENTITY_TYPE.getKey(entity.type)
        action.oldObjectIdentifier = action.objectIdentifier
        action.sourceName = SOURCE
        action.sourceProfile = player.gameProfile
        action.extraData = tag.toString()
    }
}
