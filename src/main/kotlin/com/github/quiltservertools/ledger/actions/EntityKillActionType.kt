package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.actionutils.Preview
import com.github.quiltservertools.ledger.utility.UUID
import com.github.quiltservertools.ledger.utility.getWorld
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.TagParser
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerEntity
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.Vec3

class EntityKillActionType : AbstractActionType() {
    override val identifier = "entity-kill"

    override fun getTranslationType() = "entity"

    override fun previewRollback(preview: Preview, player: ServerPlayer) {
        val world = player.server.getWorld(world)

        val entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(objectIdentifier)
        if (entityType.isEmpty) return

        val entity: LivingEntity = (entityType.get().create(world) as LivingEntity?)!!
        entity.load(TagParser.parseTag(extraData))
        entity.health = entity.invulnerableDuration.toFloat()
        entity.setDeltaMovement(Vec3.ZERO)
        entity.setRemainingFireTicks(0)
        val entityTrackerEntry = ServerEntity(world, entity, 1, false) { }
        entityTrackerEntry.addPairing(player)
        preview.spawnedEntityTrackers.add(entityTrackerEntry)
    }

    override fun previewRestore(preview: Preview, player: ServerPlayer) {
        val world = player.server.getWorld(world)

        val tag = TagParser.parseTag(extraData)
        if (tag.hasUUID("UUID")) {
            val uuid = tag.getUUID("UUID")
            val entity = world?.getEntity(uuid)
            entity?.let {
                val entityTrackerEntry = ServerEntity(world, entity, 1, false) { }
                entityTrackerEntry.removePairing(player)
                preview.removedEntityTrackers.add(entityTrackerEntry)
            }
        }
    }

    override fun rollback(server: MinecraftServer): Boolean {
        val world = server.getWorld(world)

        val entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(objectIdentifier)
        if (entityType.isPresent) {
            val entity = entityType.get().create(world)!!
            entity.load(TagParser.parseTag(extraData))
            entity.setDeltaMovement(Vec3.ZERO)
            entity.setRemainingFireTicks(0)
            if (entity is LivingEntity) entity.health = entity.invulnerableDuration.toFloat()

            world?.addFreshEntity(entity)

            return true
        }

        return false
    }

    override fun restore(server: MinecraftServer): Boolean {
        val world = server.getWorld(world)

        val uuid = TagParser.parseTag(extraData)!!.getUUID(UUID) ?: return false
        val entity = world?.getEntity(uuid)

        if (entity != null) {
            entity.remove(Entity.RemovalReason.DISCARDED)
            return true
        }

        return false
    }
}
