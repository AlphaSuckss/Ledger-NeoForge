package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.utility.UUID
import com.github.quiltservertools.ledger.utility.getWorld
import net.minecraft.nbt.TagParser
import net.minecraft.server.MinecraftServer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.TamableAnimal
import net.minecraft.world.entity.animal.horse.AbstractHorse

class EntityTameActionType : AbstractActionType(), MobActionType {
    override val identifier = "entity-tame"

    override fun getTranslationType() = "entity"

    private fun findEntity(server: MinecraftServer): Entity? {
        val tag = extraData?.let { runCatching { TagParser.parseTag(it) }.getOrNull() } ?: return null
        if (!tag.hasUUID(UUID)) return null
        return server.getWorld(world)?.getEntity(tag.getUUID(UUID))
    }

    override fun rollback(server: MinecraftServer): Boolean {
        when (val entity = findEntity(server)) {
            is TamableAnimal -> {
                entity.setOrderedToSit(false)
                entity.setInSittingPose(false)
                entity.setTame(false, true)
                entity.setOwnerUUID(null)
            }
            is AbstractHorse -> {
                entity.setTamed(false)
                entity.setOwnerUUID(null)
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
                entity.setOwnerUUID(owner)
            }
            is AbstractHorse -> {
                entity.setTamed(true)
                entity.setOwnerUUID(owner)
            }
            else -> return false
        }
        return true
    }
}
