package com.github.quiltservertools.ledger.actionutils

import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.actions.BlockBreakActionType
import com.github.quiltservertools.ledger.actions.BlockChangeActionType
import com.github.quiltservertools.ledger.actions.BlockPlaceActionType
import com.github.quiltservertools.ledger.actions.BookEditActionType
import com.github.quiltservertools.ledger.actions.EntityChangeActionType
import com.github.quiltservertools.ledger.actions.EntityKillActionType
import com.github.quiltservertools.ledger.actions.EntityLostActionType
import com.github.quiltservertools.ledger.actions.EntitySpawnActionType
import com.github.quiltservertools.ledger.actions.EntityTameActionType
import com.github.quiltservertools.ledger.actions.ItemDropActionType
import com.github.quiltservertools.ledger.actions.ItemInsertActionType
import com.github.quiltservertools.ledger.actions.ItemPickUpActionType
import com.github.quiltservertools.ledger.actions.ItemRemoveActionType
import com.github.quiltservertools.ledger.actions.PlayerDeathActionType
import com.github.quiltservertools.ledger.actions.SignEditActionType
import com.github.quiltservertools.ledger.config.LedgerSettings
import com.github.quiltservertools.ledger.utility.NbtUtils
import com.github.quiltservertools.ledger.utility.Sources
import com.github.quiltservertools.ledger.utility.putUuid
import com.github.quiltservertools.ledger.utility.saveTag
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import java.util.UUID
import com.github.quiltservertools.ledger.utility.UUID as UUID_KEY

object ActionFactory {
    fun blockBreakAction(
        world: Level,
        pos: BlockPos,
        state: BlockState,
        source: String,
        entity: BlockEntity? = null
    ): BlockBreakActionType {
        val action = BlockBreakActionType()
        setBlockData(action, pos, world, Blocks.AIR.defaultBlockState(), state, source, entity)

        return action
    }

    fun blockBreakAction(
        world: Level,
        pos: BlockPos,
        state: BlockState,
        player: Player,
        entity: BlockEntity? = null,
        source: String = Sources.PLAYER
    ): BlockChangeActionType {
        val action = blockBreakAction(world, pos, state, source, entity)
        action.sourceProfile = player.gameProfile

        return action
    }

    fun blockPlaceAction(
        world: Level,
        pos: BlockPos,
        state: BlockState,
        source: String,
        entity: BlockEntity? = null
    ): BlockChangeActionType {
        val action = BlockPlaceActionType()
        setBlockData(action, pos, world, state, Blocks.AIR.defaultBlockState(), source, entity)

        return action
    }

    fun blockPlaceAction(
        world: Level,
        pos: BlockPos,
        state: BlockState,
        player: Player,
        entity: BlockEntity? = null,
        source: String = Sources.PLAYER
    ): BlockChangeActionType {
        val action = blockPlaceAction(world, pos, state, source, entity)
        action.sourceProfile = player.gameProfile

        return action
    }

    private fun setBlockData(
        action: ActionType,
        pos: BlockPos,
        world: Level,
        state: BlockState,
        oldState: BlockState,
        source: String,
        entity: BlockEntity? = null
    ) {
        action.pos = pos
        action.world = world.dimension().location()
        action.objectIdentifier = BuiltInRegistries.BLOCK.getKey(state.block)
        action.oldObjectIdentifier = BuiltInRegistries.BLOCK.getKey(oldState.block)
        action.sourceName = source
        if (LedgerSettings.isTargetBlacklisted(
                action.identifier,
                action.objectIdentifier,
                action.oldObjectIdentifier,
                action.world
            )
        ) {
            return
        }
        action.objectState = NbtUtils.blockStateString(state)
        action.oldObjectState = NbtUtils.blockStateString(oldState)
        action.extraData = entity?.saveWithoutMetadata(world.registryAccess())?.toString()
    }

    fun itemInsertAction(world: Level, stack: ItemStack, pos: BlockPos, source: String): ItemInsertActionType {
        val action = ItemInsertActionType()
        setItemData(action, pos, world, stack, source)

        return action
    }

    fun itemInsertAction(
        world: Level,
        stack: ItemStack,
        pos: BlockPos,
        source: Player,
        sourceName: String = Sources.PLAYER
    ): ItemInsertActionType {
        val action = ItemInsertActionType()
        setItemData(action, pos, world, stack, sourceName)
        action.sourceProfile = source.gameProfile

        return action
    }

    fun itemRemoveAction(world: Level, stack: ItemStack, pos: BlockPos, source: String): ItemRemoveActionType {
        val action = ItemRemoveActionType()
        setItemData(action, pos, world, stack, source)

        return action
    }

    fun itemRemoveAction(
        world: Level,
        stack: ItemStack,
        pos: BlockPos,
        source: Player,
        sourceName: String = Sources.PLAYER
    ): ItemRemoveActionType {
        val action = ItemRemoveActionType()
        setItemData(action, pos, world, stack, sourceName)
        action.sourceProfile = source.gameProfile

        return action
    }

    fun itemPickUpAction(
        entity: ItemEntity,
        source: Player
    ): ItemPickUpActionType {
        val action = ItemPickUpActionType()

        setItemData(action, entity.blockPosition(), entity.level(), entity.item, Sources.PLAYER)

        action.oldObjectState = entity.saveTag().toString()
        action.sourceProfile = source.gameProfile

        return action
    }

    fun itemDropAction(
        entity: ItemEntity,
        source: Player
    ): ItemDropActionType {
        val action = ItemDropActionType()

        setItemData(action, entity.blockPosition(), entity.level(), entity.item, Sources.PLAYER)

        action.objectState = entity.saveTag().toString()
        action.sourceProfile = source.gameProfile

        return action
    }

    fun blockChangeAction(
        world: Level,
        pos: BlockPos,
        oldState: BlockState,
        newState: BlockState,
        oldBlockEntity: BlockEntity?,
        source: String,
        player: Player?
    ): ActionType {
        val action = BlockChangeActionType()
        setBlockData(action, pos, world, newState, oldState, source, oldBlockEntity)
        action.sourceProfile = player?.gameProfile
        return action
    }

    fun signEditAction(
        world: Level,
        pos: BlockPos,
        state: BlockState,
        oldBlockEntity: BlockEntity,
        newBlockEntity: BlockEntity,
        source: String,
        player: Player?
    ): SignEditActionType {
        val action = SignEditActionType()
        setBlockData(action, pos, world, state, state, source)
        val registries = world.registryAccess()
        val data = CompoundTag()
        data.put(SignEditActionType.OLD_TEXT, oldBlockEntity.saveWithoutMetadata(registries))
        data.put(SignEditActionType.NEW_TEXT, newBlockEntity.saveWithoutMetadata(registries))
        action.extraData = data.toString()
        action.sourceProfile = player?.gameProfile
        return action
    }

    fun bookEditAction(player: Player, oldStack: ItemStack, newStack: ItemStack): BookEditActionType {
        val action = BookEditActionType()
        val world = player.level()
        val registries = world.registryAccess()
        action.pos = player.blockPosition()
        action.world = world.dimension().location()
        action.objectIdentifier = BuiltInRegistries.ITEM.getKey(newStack.item)
        action.oldObjectIdentifier = BuiltInRegistries.ITEM.getKey(oldStack.item)
        action.sourceName = Sources.PLAYER
        action.sourceProfile = player.gameProfile
        val data = CompoundTag()
        data.put(BookEditActionType.OLD_BOOK, oldStack.saveTag(registries))
        data.put(BookEditActionType.NEW_BOOK, newStack.saveTag(registries))
        action.extraData = data.toString()
        return action
    }

    private fun setItemData(
        action: ActionType,
        pos: BlockPos,
        world: Level,
        stack: ItemStack,
        source: String
    ) {
        action.pos = pos
        action.world = world.dimension().location()
        action.objectIdentifier = BuiltInRegistries.ITEM.getKey(stack.item)
        action.sourceName = source
        action.extraData = stack.saveTag(world.registryAccess()).toString()
    }

    fun entityKillAction(world: Level, pos: BlockPos, entity: Entity, cause: DamageSource): EntityKillActionType =
        setKillData(EntityKillActionType(), world, pos, entity, cause)

    fun entityKillAction(world: Level, pos: BlockPos, entity: Entity, source: String): EntityKillActionType {
        val action = EntityKillActionType()
        setEntityData(action, pos, world, entity, source)
        return action
    }

    fun entityLostAction(
        world: Level,
        pos: BlockPos,
        entity: Entity,
        cause: DamageSource,
        owner: UUID
    ): EntityLostActionType {
        val action = setKillData(EntityLostActionType(), world, pos, entity, cause)
        action.objectState = owner.toString()
        return action
    }

    fun entitySpawnAction(world: Level, entity: Entity, player: Player?, source: String): EntitySpawnActionType {
        val action = EntitySpawnActionType()
        setEntityData(action, entity.blockPosition(), world, entity, source)
        action.sourceProfile = player?.gameProfile
        return action
    }

    fun entityTameAction(entity: Entity, player: Player): EntityTameActionType {
        val action = EntityTameActionType()
        action.pos = entity.blockPosition()
        action.world = entity.level().dimension().location()
        action.objectIdentifier = BuiltInRegistries.ENTITY_TYPE.getKey(entity.type)
        action.sourceName = Sources.PLAYER
        action.sourceProfile = player.gameProfile
        action.extraData = CompoundTag().apply { putUuid(UUID_KEY, entity.uuid) }.toString()
        return action
    }

    fun playerDeathAction(player: Player, cause: DamageSource): PlayerDeathActionType {
        val action = PlayerDeathActionType()
        val killer = cause.entity ?: player.killCredit
        val causeId = cause.typeHolder().unwrapKey().map { it.location() }
            .orElseGet { ResourceLocation.withDefaultNamespace(cause.msgId.lowercase().filter(ResourceLocation::validPathChar)) }

        action.pos = player.blockPosition()
        action.world = player.level().dimension().location()
        action.sourceName = Sources.PLAYER
        action.sourceProfile = player.gameProfile
        action.objectIdentifier = killer?.let { BuiltInRegistries.ENTITY_TYPE.getKey(it.type) } ?: causeId

        val tag = CompoundTag()
        tag.putString(PlayerDeathActionType.CAUSE, causeId.toString())
        tag.putString(PlayerDeathActionType.MESSAGE, player.combatTracker.deathMessage.string)
        if (killer != null) {
            tag.putBoolean(PlayerDeathActionType.BY_ENTITY, true)
            if (killer is Player || killer.hasCustomName()) {
                tag.putString(PlayerDeathActionType.KILLER, killer.name.string)
            }
        }
        action.extraData = tag.toString()
        return action
    }

    private fun <T : ActionType> setKillData(
        action: T,
        world: Level,
        pos: BlockPos,
        entity: Entity,
        cause: DamageSource
    ): T {
        val killer = cause.entity

        when {
            killer is Player -> {
                setEntityData(action, pos, world, entity, Sources.PLAYER)
                action.sourceProfile = killer.gameProfile
            }
            killer != null -> {
                val source = BuiltInRegistries.ENTITY_TYPE.getKey(killer.type).path
                setEntityData(action, pos, world, entity, source)
            }
            else -> {
                setEntityData(action, pos, world, entity, cause.msgId)
            }
        }

        return action
    }

    private fun setEntityData(
        action: ActionType,
        pos: BlockPos,
        world: Level,
        entity: Entity,
        source: String
    ) {
        action.pos = pos
        action.world = world.dimension().location()
        action.objectIdentifier = BuiltInRegistries.ENTITY_TYPE.getKey(entity.type)
        action.sourceName = source
        action.extraData = entity.saveTag().toString()
    }

    fun entityChangeAction(
        world: Level,
        pos: BlockPos,
        oldEntityTags: CompoundTag,
        entity: Entity,
        itemStack: ItemStack?,
        entityActor: Entity?,
        sourceType: String
    ): EntityChangeActionType {
        val action = EntityChangeActionType()

        action.pos = pos
        action.world = world.dimension().location()
        action.objectIdentifier = BuiltInRegistries.ENTITY_TYPE.getKey(entity.type)
        action.oldObjectIdentifier = BuiltInRegistries.ENTITY_TYPE.getKey(entity.type)

        if (itemStack != null) {
            action.extraData = itemStack.saveTag(world.registryAccess()).toString()
        }
        action.oldObjectState = oldEntityTags.toString()
        action.objectState = entity.saveTag().toString()
        action.sourceName = sourceType

        if (entityActor is Player) {
            action.sourceProfile = entityActor.gameProfile
        }

        return action
    }
}
