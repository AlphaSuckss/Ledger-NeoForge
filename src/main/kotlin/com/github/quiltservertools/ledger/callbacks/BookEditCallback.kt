package com.github.quiltservertools.ledger.callbacks

import com.github.quiltservertools.ledger.utility.guard
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack

fun interface BookEditCallback {
    fun edit(player: Player, oldStack: ItemStack, newStack: ItemStack)

    companion object {
        @JvmField
        val EVENT: Event<BookEditCallback> =
            EventFactory.createArrayBacked(BookEditCallback::class.java) { listeners ->
                BookEditCallback { player, oldStack, newStack ->
                    for (listener in listeners) {
                        guard("BookEditCallback") {
                            listener.edit(player, oldStack, newStack)
                        }
                    }
                }
            }
    }
}
