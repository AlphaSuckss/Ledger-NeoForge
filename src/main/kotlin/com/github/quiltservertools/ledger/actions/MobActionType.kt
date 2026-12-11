package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.actionutils.Preview
import com.github.quiltservertools.ledger.utility.UUID
import com.github.quiltservertools.ledger.utility.getUuidOrNull
import com.github.quiltservertools.ledger.utility.readValues
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.TagParser
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ClientGamePacketListener
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerEntity
import net.minecraft.world.entity.UpdateInterval
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.Vec3
import java.util.function.Predicate

interface MobActionType : ActionType

private object NoopSynchronizer : ServerEntity.Synchronizer {
    override fun sendToTrackingPlayers(packet: Packet<in ClientGamePacketListener>) = Unit
    override fun sendToTrackingPlayersAndSelf(packet: Packet<in ClientGamePacketListener>) = Unit
    override fun sendToTrackingPlayersFiltered(packet: Packet<in ClientGamePacketListener>, filter: Predicate<ServerPlayer>) = Unit
}

internal object MobActions {
    private fun parse(data: String?): CompoundTag? =
        data?.let { runCatching { TagParser.parseCompoundFully(it) }.getOrNull() }

    private fun findEntity(world: ServerLevel, tag: CompoundTag): Entity? =
        tag.getUuidOrNull(UUID)?.let { world.getEntity(it) }

    private fun create(world: ServerLevel, pos: BlockPos, type: Identifier, data: String?): Entity? {
        if (pos.y < world.minY) return null
        val tag = parse(data) ?: return null
        if (findEntity(world, tag)?.isAlive == true) return null
        val entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(type).orElse(null) ?: return null
        val entity = entityType.create(world, EntitySpawnReason.COMMAND) ?: return null
        readValues("ledger:mob@$pos", world.registryAccess(), tag) { entity.load(it) }
        reset(entity)
        return entity
    }

    private fun reset(entity: Entity) {
        entity.deltaMovement = Vec3.ZERO
        entity.remainingFireTicks = 0
        entity.fallDistance = 0.0
        entity.airSupply = entity.maxAirSupply
        if (entity is LivingEntity) {
            entity.health = entity.maxHealth
            entity.deathTime = 0
            entity.hurtTime = 0
        }
    }

    fun spawn(world: ServerLevel?, pos: BlockPos, type: Identifier, data: String?): Boolean {
        if (world == null) return false
        val entity = create(world, pos, type, data) ?: return false
        world.getEntity(entity.uuid)?.discard()
        return world.addFreshEntity(entity)
    }

    fun remove(world: ServerLevel?, data: String?): Boolean {
        if (world == null) return false
        val tag = parse(data) ?: return false
        val entity = findEntity(world, tag) ?: return false
        entity.remove(Entity.RemovalReason.DISCARDED)
        return true
    }

    fun previewSpawn(preview: Preview, player: ServerPlayer, world: ServerLevel?, pos: BlockPos, type: Identifier, data: String?) {
        if (world == null) return
        val entity = create(world, pos, type, data) ?: return
        val entityTrackerEntry = ServerEntity(world, entity, UpdateInterval.periodic(1), false, NoopSynchronizer)
        entityTrackerEntry.addPairing(player)
        preview.spawnedEntityTrackers.add(entityTrackerEntry)
    }

    fun previewRemove(preview: Preview, player: ServerPlayer, world: ServerLevel?, data: String?) {
        if (world == null) return
        val tag = parse(data) ?: return
        val entity = findEntity(world, tag) ?: return
        val entityTrackerEntry = ServerEntity(world, entity, UpdateInterval.periodic(1), false, NoopSynchronizer)
        entityTrackerEntry.removePairing(player)
        preview.removedEntityTrackers.add(entityTrackerEntry)
    }
}
