package com.github.quiltservertools.ledger.utility

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack

interface HandlerWithContext {
    fun getPlayer(): ServerPlayer?
    fun getPos(): BlockPos?
    fun setPos(pos: BlockPos)
    fun onStackChanged(old: ItemStack, new: ItemStack, pos: BlockPos)
}
