package com.github.quiltservertools.ledger.callbacks

import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level

fun interface EntitySpawnCallback {
    fun spawn(world: Level, entity: Entity, player: Player?, source: String)

    companion object {
        @JvmField
        val EVENT: Event<EntitySpawnCallback> =
            EventFactory.createArrayBacked(EntitySpawnCallback::class.java) { listeners ->
                EntitySpawnCallback { world, entity, player, source ->
                    for (listener in listeners) {
                        listener.spawn(world, entity, player, source)
                    }
                }
            }
    }
}
