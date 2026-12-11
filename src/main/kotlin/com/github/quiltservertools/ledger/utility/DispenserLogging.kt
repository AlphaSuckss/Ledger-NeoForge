package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback
import com.github.quiltservertools.ledger.callbacks.ItemInsertCallback
import com.github.quiltservertools.ledger.callbacks.ItemRemoveCallback
import net.minecraft.core.BlockPos
import net.minecraft.core.BlockSource
import net.minecraft.world.Container
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.DispenserBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.DispenserBlockEntity
import net.minecraft.world.level.block.state.BlockState

class DispenserSnapshot(
    val contents: Map<ItemData, Int>,
    val prototypes: Map<ItemData, ItemStack>,
    val front: BlockPos,
    val frontState: BlockState,
    val frontEntity: BlockEntity?
)

object DispenserLogging {
    private fun count(container: Container, replace: ItemStack?, replacement: ItemStack?): Pair<Map<ItemData, Int>, Map<ItemData, ItemStack>> {
        val counts = HashMap<ItemData, Int>()
        val prototypes = HashMap<ItemData, ItemStack>()
        for (slot in 0 until container.containerSize) {
            var stack = container.getItem(slot)
            if (replace != null && stack === replace) stack = replacement ?: ItemStack.EMPTY
            if (stack.isEmpty) continue
            val key = ItemData(stack)
            counts.merge(key, stack.count, Int::plus)
            prototypes.putIfAbsent(key, stack.copyWithCount(1))
        }
        return counts to prototypes
    }

    @JvmStatic
    fun before(source: BlockSource): DispenserSnapshot {
        val (counts, prototypes) = count(source.getEntity<DispenserBlockEntity>(), null, null)
        val front = source.pos.relative(source.blockState.getValue(DispenserBlock.FACING))
        val frontState = source.level.getBlockState(front)
        val frontEntity = if (frontState.hasBlockEntity()) source.level.getBlockEntity(front) else null
        return DispenserSnapshot(counts, prototypes, front, frontState, frontEntity)
    }

    @JvmStatic
    fun after(source: BlockSource, snapshot: DispenserSnapshot, dispensed: ItemStack, result: ItemStack, frontHandled: Boolean) {
        val level = source.level
        val pos = source.pos
        val (counts, prototypes) = count(source.getEntity<DispenserBlockEntity>(), dispensed, result)

        for (key in snapshot.contents.keys + counts.keys) {
            val difference = (counts[key] ?: 0) - (snapshot.contents[key] ?: 0)
            if (difference == 0) continue
            val prototype = prototypes[key] ?: snapshot.prototypes[key] ?: continue
            var remaining = kotlin.math.abs(difference)
            while (remaining > 0) {
                val stack = prototype.copyWithCount(minOf(remaining, prototype.maxStackSize))
                remaining -= stack.count
                if (difference > 0) {
                    ItemInsertCallback.EVENT.invoker().insert(stack, pos, level, Sources.DISPENSER, null)
                } else {
                    ItemRemoveCallback.EVENT.invoker().remove(stack, pos, level, Sources.DISPENSER, null)
                }
            }
        }

        if (frontHandled) return
        val frontState = level.getBlockState(snapshot.front)
        if (frontState == snapshot.frontState) return
        BlockChangeCallback.EVENT.invoker().changeBlock(
            level,
            snapshot.front,
            snapshot.frontState,
            frontState,
            snapshot.frontEntity,
            level.getBlockEntity(snapshot.front),
            Sources.DISPENSER,
            null
        )
    }
}
