package com.github.quiltservertools.ledger.compat.carryon

import com.github.quiltservertools.ledger.actions.AbstractActionType
import com.github.quiltservertools.ledger.utility.UUID
import com.github.quiltservertools.ledger.utility.getUuidOrNull
import com.github.quiltservertools.ledger.utility.getWorld
import com.github.quiltservertools.ledger.utility.readValues
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.TagParser
import net.minecraft.server.MinecraftServer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.phys.Vec3

abstract class CarriedEntityActionType : AbstractActionType() {
    override fun getTranslationType() = "entity"

    protected fun spawn(server: MinecraftServer): Boolean {
        val world = server.getWorld(world) ?: return false
        val tag = extraData?.let { TagParser.parseCompoundFully(it) } ?: return false
        if (tag.getUuidOrNull(UUID)?.let { world.getEntity(it) } != null) return false

        val type = BuiltInRegistries.ENTITY_TYPE.getOptional(objectIdentifier)
        if (type.isEmpty) return false
        val entity = type.get().create(world, EntitySpawnReason.COMMAND) ?: return false
        readValues("ledger:carryon@$pos", world.registryAccess(), tag) { entity.load(it) }
        entity.setDeltaMovement(Vec3.ZERO)
        return world.addFreshEntity(entity)
    }

    protected fun discard(server: MinecraftServer): Boolean {
        val world = server.getWorld(world) ?: return false
        val tag = extraData?.let { TagParser.parseCompoundFully(it) } ?: return false
        val uuid = tag.getUuidOrNull(UUID) ?: return false
        val entity = world.getEntity(uuid) ?: return false
        entity.remove(Entity.RemovalReason.DISCARDED)
        return true
    }
}

class CarryOnPickupActionType : CarriedEntityActionType() {
    override val identifier = "carryon-pickup"

    override fun rollback(server: MinecraftServer) = spawn(server)

    override fun restore(server: MinecraftServer) = discard(server)
}

class CarryOnPlaceActionType : CarriedEntityActionType() {
    override val identifier = "carryon-place"

    override fun rollback(server: MinecraftServer) = discard(server)

    override fun restore(server: MinecraftServer) = spawn(server)
}
