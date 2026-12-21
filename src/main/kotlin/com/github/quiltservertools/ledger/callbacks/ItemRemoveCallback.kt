package com.github.quiltservertools.ledger.callbacks

import com.github.quiltservertools.ledger.utility.guard
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack

fun interface ItemRemoveCallback {
    fun remove(stack: ItemStack, pos: BlockPos, world: ServerLevel, source: String, player: ServerPlayer?)

    companion object {
        @JvmField
        val EVENT: Event<ItemRemoveCallback> =
            EventFactory.createArrayBacked(ItemRemoveCallback::class.java) { listeners ->
                ItemRemoveCallback { stack, pos, world, source, player ->
                    for (listener in listeners) {
                        guard("ItemRemoveCallback") {
                            listener.remove(stack, pos, world, source, player)
                        }
                    }
                }
            }
    }
}
