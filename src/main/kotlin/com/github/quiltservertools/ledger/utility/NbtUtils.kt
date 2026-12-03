package com.github.quiltservertools.ledger.utility

import com.mojang.serialization.Dynamic
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.Tag
import net.minecraft.nbt.TagParser
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.datafix.DataFixers
import net.minecraft.util.datafix.fixes.References
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.nbt.NbtUtils as McNbtUtils

const val ITEM_NBT_DATA_VERSION = 3817
const val ITEM_COMPONENTS_DATA_VERSION = 3825

const val PROPERTIES = "Properties"
const val COUNT_PRE_1_20_5 = "Count"
const val COUNT = "count"
const val UUID = "UUID"

object NbtUtils {
    fun blockStateToProperties(state: BlockState): CompoundTag? {
        val stateTag = McNbtUtils.writeBlockState(state)
        if (state.block.defaultBlockState() == state) return null
        return if (stateTag.contains(
                PROPERTIES,
                Tag.TAG_COMPOUND.toInt()
            )
        ) {
            stateTag.getCompound(PROPERTIES)
        } else {
            null
        }
    }

    fun blockStateFromProperties(tag: CompoundTag, name: ResourceLocation): BlockState {
        val stateTag = CompoundTag()
        stateTag.putString("Name", name.toString())
        stateTag.put(PROPERTIES, tag)
        return McNbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), stateTag)
    }

    fun itemFromProperties(tag: String?, name: ResourceLocation, registries: HolderLookup.Provider): ItemStack {
        val extraDataTag = TagParser.parseTag(tag ?: "{}")
        var itemTag = extraDataTag
        if (!extraDataTag.contains(COUNT)) {
            itemTag.putString("id", name.toString())
            if (!itemTag.contains(COUNT_PRE_1_20_5)) {
                itemTag.putByte(COUNT_PRE_1_20_5, 1)
            }
            itemTag = DataFixers.getDataFixer().update(
                References.ITEM_STACK,
                Dynamic(NbtOps.INSTANCE, itemTag), ITEM_NBT_DATA_VERSION, ITEM_COMPONENTS_DATA_VERSION
            ).cast(NbtOps.INSTANCE) as CompoundTag?
        }

        return ItemStack.parse(registries, itemTag).orElse(ItemStack.EMPTY)
    }
}
