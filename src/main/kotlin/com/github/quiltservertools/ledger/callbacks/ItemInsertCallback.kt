package com.github.quiltservertools.ledger.callbacks

import com.github.quiltservertools.ledger.utility.guard
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack

fun interface ItemInsertCallback {
    fun insert(stack: ItemStack, pos: BlockPos, world: ServerLevel, source: String, player: ServerPlayer?)

    companion object {
        @JvmField
        val EVENT: Event<ItemInsertCallback> =
            EventFactory.createArrayBacked(ItemInsertCallback::class.java) { listeners ->
                ItemInsertCallback { stack, pos, world, source, player ->
                    for (listener in listeners) {
                        guard("ItemInsertCallback") {
                            listener.insert(stack, pos, world, source, player)
                        }
                    }
                }
            }
    }
}
