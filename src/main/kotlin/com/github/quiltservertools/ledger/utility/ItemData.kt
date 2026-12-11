package com.github.quiltservertools.ledger.utility

import net.minecraft.nbt.CompoundTag
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack

data class ItemData(val item: Item, val changes: CompoundTag?) {
    constructor(stack: ItemStack) : this(stack.item, stack.tag?.copy())

    fun toStack(): ItemStack {
        val stack = ItemStack(item)
        stack.tag = changes?.copy()
        return stack
    }
}
