package com.github.quiltservertools.ledger.compat.create

import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.actionutils.ActionFactory
import com.github.quiltservertools.ledger.compat.Compat
import com.github.quiltservertools.ledger.compat.OwnerResolver
import com.github.quiltservertools.ledger.config.CompatSpec
import com.github.quiltservertools.ledger.config.LedgerSettings
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.github.quiltservertools.ledger.utility.NbtUtils
import com.mojang.authlib.GameProfile
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.common.util.FakePlayer

object CreateCompat {
    const val SOURCE = "create"
    private const val MAX_SOURCE_LENGTH = 30

    private const val STACK_SIZE = 8

    private class Context(val blockEntity: BlockEntity?, val entity: Entity?, val controller: BlockPos?)

    private class Contexts {
        var blockEntities = arrayOfNulls<BlockEntity>(STACK_SIZE)
        var entities = arrayOfNulls<Entity>(STACK_SIZE)
        var controllers = arrayOfNulls<BlockPos>(STACK_SIZE)
        var size = 0

        fun push(blockEntity: BlockEntity?, entity: Entity?, controller: BlockPos?) {
            if (size == blockEntities.size) {
                blockEntities = blockEntities.copyOf(size * 2)
                entities = entities.copyOf(size * 2)
                controllers = controllers.copyOf(size * 2)
            }
            blockEntities[size] = blockEntity
            entities[size] = entity
            controllers[size] = controller
            size++
        }

        fun pop() {
            if (size == 0) return
            size--
            blockEntities[size] = null
            entities[size] = null
            controllers[size] = null
        }

        fun top(): Context? =
            if (size == 0) null else Context(blockEntities[size - 1], entities[size - 1], controllers[size - 1])

        fun clear() {
            while (size > 0) pop()
        }
    }

    class BlockSnapshot(val pos: BlockPos, val state: BlockState, val tag: CompoundTag?)

    private val contexts = ThreadLocal.withInitial { Contexts() }

    private val trackedNames = setOf(
        "com.simibubi.create.content.contraptions.IControlContraption",
        "com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity",
        "com.simibubi.create.content.trains.station.StationBlockEntity",
        "com.simibubi.create.content.contraptions.gantry.GantryCarriageBlockEntity",
        "com.simibubi.create.content.contraptions.mounted.CartAssemblerBlockEntity"
    )
    private const val FLUID_PACKAGE = "com.simibubi.create.content.fluids."

    private val tracked = object : ClassValue<Boolean>() {
        override fun computeValue(type: Class<*>): Boolean {
            if (type.name.startsWith(FLUID_PACKAGE)) return true
            var current: Class<*>? = type
            while (current != null) {
                if (current.name in trackedNames) return true
                if (current.interfaces.any { implemented(it) }) return true
                current = current.superclass
            }
            return false
        }

        private fun implemented(type: Class<*>): Boolean =
            type.name in trackedNames || type.interfaces.any { implemented(it) }
    }

    fun enabled(): Boolean = Compat.enabled(Compat.CREATE, CompatSpec.create)

    fun isCreateFakePlayer(player: FakePlayer): Boolean =
        enabled() && player.javaClass.name.startsWith("com.simibubi.create.")

    fun fakePlayerSource(player: FakePlayer): String =
        source(player.javaClass.simpleName.removeSuffix("FakePlayer").lowercase().ifEmpty { "fake_player" })

    private fun source(machine: String) = "$SOURCE:$machine".take(MAX_SOURCE_LENGTH)

    @JvmStatic
    fun pushBlockEntity(blockEntity: BlockEntity) {
        if (!tracked.get(blockEntity.javaClass) || !enabled()) return
        contexts.get().push(blockEntity, null, null)
    }

    @JvmStatic
    fun popBlockEntity(blockEntity: BlockEntity) {
        val stack = contexts.get()
        if (stack.size > 0 && stack.blockEntities[stack.size - 1] === blockEntity) stack.pop()
    }

    @JvmStatic
    fun pushEntity(entity: Entity, controller: BlockPos?) {
        contexts.get().push(null, entity, controller)
    }

    @JvmStatic
    fun pop() {
        contexts.get().pop()
    }

    fun clear() {
        contexts.get().clear()
    }

    @JvmStatic
    fun snapshot(level: Level, pos: BlockPos): BlockSnapshot? {
        if (level.isClientSide || !enabled()) return null
        val tag = level.getBlockEntity(pos)?.saveWithoutMetadata(level.registryAccess())
        return BlockSnapshot(pos.immutable(), level.getBlockState(pos), tag)
    }

    @JvmStatic
    fun snapshotAll(level: Level, positions: Collection<BlockPos>): List<BlockSnapshot>? {
        if (level.isClientSide || !enabled()) return null
        return positions.mapNotNull { snapshot(level, it) }
    }

    @JvmStatic
    fun recordPlacement(list: Any?, level: Level, pos: BlockPos): Any? {
        if (level.isClientSide || !enabled()) return list
        @Suppress("UNCHECKED_CAST")
        val placed = list as? LinkedHashMap<BlockPos, BlockState> ?: LinkedHashMap()
        placed.putIfAbsent(pos.immutable(), level.getBlockState(pos))
        return placed
    }

    @JvmStatic
    fun onDestroyed(level: Level, snapshot: Any?, player: Player?) {
        val before = snapshot as? BlockSnapshot ?: return
        submit(level, listOfNotNull(removal(level, before)), player, null)
    }

    @JvmStatic
    fun onRemoved(level: Level, snapshots: Any?, entity: Entity?) {
        val before = (snapshots as? List<*>)?.filterIsInstance<BlockSnapshot>() ?: return
        submit(level, before.mapNotNull { moved(level, it.pos, it.state, it.tag) }, null, entity)
    }

    @JvmStatic
    fun onPlaced(level: Level, placed: Any?, entity: Entity?) {
        val before = (placed as? Map<*, *>) ?: return
        val actions = before.mapNotNull { (pos, state) ->
            if (pos is BlockPos && state is BlockState) moved(level, pos, state, null) else null
        }
        submit(level, actions, null, entity)
    }

    private fun moved(level: Level, pos: BlockPos, oldState: BlockState, tag: CompoundTag?): ActionType? {
        val state = level.getBlockState(pos)
        if (state == oldState) return null
        val action = ContraptionMoveActionType()
        action.pos = pos
        action.world = level.dimension().location()
        action.objectIdentifier = BuiltInRegistries.BLOCK.getKey(state.block)
        action.oldObjectIdentifier = BuiltInRegistries.BLOCK.getKey(oldState.block)
        if (LedgerSettings.isTargetBlacklisted(action.identifier, action.objectIdentifier, action.oldObjectIdentifier, action.world)) {
            return null
        }
        action.objectState = NbtUtils.blockStateString(state)
        action.oldObjectState = NbtUtils.blockStateString(oldState)
        action.extraData = (tag ?: level.getBlockEntity(pos)?.saveWithoutMetadata(level.registryAccess()))?.asString
        return action
    }

    @JvmStatic
    fun onReplanted(level: Level, pos: BlockPos, oldState: BlockState) {
        if (level.isClientSide || !enabled()) return
        submit(level, listOfNotNull(placement(level, pos, oldState)), null, null)
    }

    private fun removal(level: Level, before: BlockSnapshot): ActionType? {
        val after = level.getBlockState(before.pos)
        if (after == before.state) return null
        val action = if (after.isAir) {
            ActionFactory.blockBreakAction(level, before.pos, before.state, SOURCE)
        } else {
            ActionFactory.blockChangeAction(level, before.pos, before.state, after, null, SOURCE, null)
        }
        action.extraData = before.tag?.asString
        return action
    }

    private fun placement(level: Level, pos: BlockPos, oldState: BlockState): ActionType? {
        val state = level.getBlockState(pos)
        if (state == oldState || state.isAir) return null
        return if (oldState.isAir || oldState.block is LiquidBlock) {
            ActionFactory.blockPlaceAction(level, pos, state, SOURCE, level.getBlockEntity(pos))
        } else {
            ActionFactory.blockChangeAction(level, pos, oldState, state, null, SOURCE, null)
        }
    }

    private fun submit(level: Level, actions: List<ActionType>, player: Player?, entity: Entity?) {
        if (actions.isEmpty()) return
        if (player != null) {
            actions.forEach {
                it.sourceProfile = player.gameProfile
                if (player !is FakePlayer) it.sourceName = SOURCE
                ActionQueueService.addToQueue(it)
            }
            return
        }

        val context = contexts.get().top() ?: entity?.let { Context(null, it, null) }
        val apply = { name: String, owner: GameProfile? ->
            actions.forEach {
                it.sourceName = name
                it.sourceProfile = owner
                ActionQueueService.addToQueue(it)
            }
        }
        if (context == null) {
            apply(SOURCE, null)
            return
        }

        val machineEntity = context.blockEntity
            ?: context.controller?.let { level.getBlockEntity(it) }
        val machine = when {
            machineEntity != null -> BuiltInRegistries.BLOCK.getKey(machineEntity.blockState.block).path
            context.entity != null -> BuiltInRegistries.ENTITY_TYPE.getKey(context.entity.type).path
            else -> "machine"
        }
        machineEntity?.let { OwnerResolver.fromBlockEntity(it) }?.let {
            apply(SOURCE, it)
            return
        }
        val lookup = machineEntity?.let { entity ->
            OwnerResolver.lookupOwner(entity) { owner -> apply(if (owner != null) SOURCE else source(machine), owner) }
        } ?: false
        if (lookup) return
        OwnerResolver.resolve(level, machineEntity?.blockPos ?: context.controller) { owner ->
            apply(if (owner != null) SOURCE else source(machine), owner)
        }
    }
}
