package com.github.quiltservertools.ledger.callbacks

import com.github.quiltservertools.ledger.utility.guard
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player

fun interface ItemDropCallback {
    fun drop(entity: ItemEntity, player: Player)

    companion object {
        @JvmField
        val EVENT: Event<ItemDropCallback> = EventFactory.createArrayBacked(ItemDropCallback::class.java) { listeners ->
            ItemDropCallback { entity, player ->
                for (listener in listeners) {
                    guard("ItemDropCallback") {
                        listener.drop(entity, player)
                    }
                }
            }
        }
    }
}
