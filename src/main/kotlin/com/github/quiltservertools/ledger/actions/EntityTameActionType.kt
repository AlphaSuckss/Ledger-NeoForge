package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.mixin.entities.AbstractHorseAccessor
import com.github.quiltservertools.ledger.utility.UUID
import com.github.quiltservertools.ledger.utility.getUuidOrNull
import com.github.quiltservertools.ledger.utility.getWorld
import net.minecraft.nbt.TagParser
import net.minecraft.server.MinecraftServer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityReference
import net.minecraft.world.entity.TamableAnimal
import net.minecraft.world.entity.animal.equine.AbstractHorse

class EntityTameActionType : AbstractActionType(), MobActionType {
    override val identifier = "entity-tame"

    override fun getTranslationType() = "entity"

    private fun findEntity(server: MinecraftServer): Entity? {
        val tag = extraData?.let { runCatching { TagParser.parseCompoundFully(it) }.getOrNull() } ?: return null
        val uuid = tag.getUuidOrNull(UUID) ?: return null
        return server.getWorld(world)?.getEntity(uuid)
    }

    override fun rollback(server: MinecraftServer): Boolean {
        when (val entity = findEntity(server)) {
            is TamableAnimal -> {
                entity.setOrderedToSit(false)
                entity.setInSittingPose(false)
                entity.setTame(false, true)
                entity.setOwnerReference(null)
            }
            is AbstractHorse -> {
                entity.setTamed(false)
                (entity as AbstractHorseAccessor).`ledger$setOwner`(null)
            }
            else -> return false
        }
        return true
    }

    override fun restore(server: MinecraftServer): Boolean {
        val owner = sourceProfile?.id ?: return false
        when (val entity = findEntity(server)) {
            is TamableAnimal -> {
                entity.setTame(true, true)
                entity.setOwnerReference(EntityReference.of(owner))
            }
            is AbstractHorse -> {
                entity.setTamed(true)
                (entity as AbstractHorseAccessor).`ledger$setOwner`(EntityReference.of(owner))
            }
            else -> return false
        }
        return true
    }
}
