package com.github.quiltservertools.ledger.utility

import com.mojang.logging.LogUtils
import com.mojang.serialization.Dynamic
import net.minecraft.core.HolderLookup
import net.minecraft.core.UUIDUtil
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.TagParser
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.ProblemReporter
import net.minecraft.util.datafix.DataFixers
import net.minecraft.util.datafix.fixes.References
import net.minecraft.world.entity.Entity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput
import net.minecraft.world.level.storage.ValueInput
import java.util.concurrent.ConcurrentHashMap
import net.minecraft.nbt.NbtUtils as McNbtUtils

const val ITEM_NBT_DATA_VERSION = 3817
const val ITEM_COMPONENTS_DATA_VERSION = 3825

const val PROPERTIES = "Properties"
const val COUNT_PRE_1_20_5 = "Count"
const val COUNT = "count"
const val UUID = "UUID"
private const val MAX_PARSED_STATES = 4096

fun CompoundTag.getUuidOrNull(key: String): java.util.UUID? = read(key, UUIDUtil.CODEC).orElse(null)

fun CompoundTag.putUuid(key: String, uuid: java.util.UUID) = store(key, UUIDUtil.CODEC, uuid)

object NbtUtils {
    private const val NO_PROPERTIES = ""
    private val stateStrings = ConcurrentHashMap<BlockState, String>()
    private val parsedStates = ConcurrentHashMap<ResourceLocation, ConcurrentHashMap<String, BlockState>>()

    fun blockStateString(state: BlockState): String? {
        val cached = stateStrings[state] ?: (blockStateToProperties(state)?.toString() ?: NO_PROPERTIES).also {
            stateStrings[state] = it
        }
        return cached.ifEmpty { null }
    }

    fun parseBlockState(properties: String, name: ResourceLocation): BlockState {
        val byName = parsedStates.computeIfAbsent(name) { ConcurrentHashMap() }
        byName[properties]?.let { return it }
        val state = blockStateFromProperties(TagParser.parseCompoundFully(properties), name)
        if (byName.size < MAX_PARSED_STATES) byName[properties] = state
        return state
    }

    fun blockStateToProperties(state: BlockState): CompoundTag? {
        val stateTag = McNbtUtils.writeBlockState(state)
        if (state.block.defaultBlockState() == state) return null
        return stateTag.getCompound(PROPERTIES).orElse(null)
    }

    fun blockStateFromProperties(tag: CompoundTag, name: ResourceLocation): BlockState {
        val stateTag = CompoundTag()
        stateTag.putString("Name", name.toString())
        stateTag.put(PROPERTIES, tag)
        return McNbtUtils.readBlockState(BuiltInRegistries.BLOCK, stateTag)
    }

    fun itemFromProperties(tag: String?, name: ResourceLocation, registries: HolderLookup.Provider): ItemStack {
        val extraDataTag = TagParser.parseCompoundFully(tag ?: "{}")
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

        return parseItemStack(registries, itemTag)
    }
}

private val LOGGER = LogUtils.getLogger()

fun <T> readValues(context: String, registries: HolderLookup.Provider, tag: CompoundTag, block: (ValueInput) -> T): T =
    ProblemReporter.ScopedCollector({ context }, LOGGER).use { block(TagValueInput.create(it, registries, tag)) }

fun Entity.saveTag(): CompoundTag =
    ProblemReporter.ScopedCollector(problemPath(), LOGGER).use {
        val output = TagValueOutput.createWithContext(it, registryAccess())
        saveWithoutId(output)
        output.buildResult()
    }

fun ItemStack.saveTag(registries: HolderLookup.Provider): CompoundTag =
    ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), this).getOrThrow() as CompoundTag

fun parseItemStack(registries: HolderLookup.Provider, tag: CompoundTag?): ItemStack {
    if (tag == null) return ItemStack.EMPTY
    return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag)
        .resultOrPartial { LOGGER.error("Tried to load invalid item: '{}'", it) }
        .orElse(ItemStack.EMPTY)
}
