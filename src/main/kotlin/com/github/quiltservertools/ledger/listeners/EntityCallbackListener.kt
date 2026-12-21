package com.github.quiltservertools.ledger.listeners

import com.github.quiltservertools.ledger.actionutils.ActionFactory
import com.github.quiltservertools.ledger.callbacks.EntityKillCallback
import com.github.quiltservertools.ledger.callbacks.EntityModifyCallback
import com.github.quiltservertools.ledger.callbacks.EntitySpawnCallback
import com.github.quiltservertools.ledger.config.ActionsSpec
import com.github.quiltservertools.ledger.config.LedgerSettings
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.github.quiltservertools.ledger.logWarn
import com.github.quiltservertools.ledger.utility.DeathDrops
import com.github.quiltservertools.ledger.utility.guard
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.OwnableEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.neoforged.bus.api.EventPriority
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent

fun registerEntityListeners() {
    EntityKillCallback.EVENT.register(::onKill)
    EntityModifyCallback.EVENT.register(::onModify)
    EntitySpawnCallback.EVENT.register(::onSpawn)
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDeathEvent::class.java) { guard("EntityCallbackListener.onPlayerDeath") { onPlayerDeath(it) } }
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, AnimalTameEvent::class.java) { guard("EntityCallbackListener.onTame") { onTame(it) } }
    DeathDrops.register()
}

private fun onKill(
    world: Level,
    pos: BlockPos,
    entity: Entity,
    source: DamageSource
) {
    if (entity is Player) return

    val owner = (entity as? OwnableEntity)?.ownerReference?.uuid
    val action = if (owner != null && LedgerSettings.flag(ActionsSpec.trackPetDeaths)) {
        ActionFactory.entityLostAction(world, pos, entity, source, owner)
    } else if (LedgerSettings.flag(ActionsSpec.trackMobKills)) {
        ActionFactory.entityKillAction(world, pos, entity, source)
    } else {
        return
    }
    if (entity is LivingEntity && DeathDrops.hold(entity, action)) return
    ActionQueueService.addToQueue(action)
}

fun onEntityRemoved(world: Level, pos: BlockPos, entity: Entity, source: String) {
    if (!LedgerSettings.flag(ActionsSpec.trackMobKills)) return
    ActionQueueService.addToQueue(ActionFactory.entityKillAction(world, pos, entity, source))
}

private fun onSpawn(world: Level, entity: Entity, player: Player?, source: String) {
    if (world.isClientSide || !LedgerSettings.flag(ActionsSpec.trackSpawnEggs)) return
    ActionQueueService.addToQueue(ActionFactory.entitySpawnAction(world, entity, player, source))
}

private fun onPlayerDeath(event: LivingDeathEvent) {
    val player = event.entity as? ServerPlayer ?: return
    if (!LedgerSettings.flag(ActionsSpec.trackPlayerDeaths)) return
    try {
        ActionQueueService.addToQueue(ActionFactory.playerDeathAction(player, event.source))
    } catch (e: Exception) {
        logWarn("Failed to log the death of ${player.scoreboardName}", e)
    }
}

private fun onTame(event: AnimalTameEvent) {
    val animal = event.animal
    if (animal.level().isClientSide || !LedgerSettings.flag(ActionsSpec.trackTaming)) return
    ActionQueueService.addToQueue(ActionFactory.entityTameAction(animal, event.tamer))
}

private fun onModify(
    world: Level,
    pos: BlockPos,
    oldEntityTags: CompoundTag,
    entity: Entity,
    itemStack: ItemStack?,
    entityActor: Entity?,
    sourceType: String
) {
    ActionQueueService.addToQueue(
        ActionFactory.entityChangeAction(world, pos, oldEntityTags, entity, itemStack, entityActor, sourceType)
    )
}
