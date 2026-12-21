package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.github.quiltservertools.ledger.utility.guard
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.TagParser
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.event.entity.living.LivingDropsEvent
import net.minecraftforge.eventbus.api.EventPriority
import java.util.IdentityHashMap

object DeathDrops {
    private const val SLOT = "Slot"
    private const val CHESTED = "ChestedHorse"
    private const val EQUIPMENT = "equipment"

    private class Death {
        val actions = ArrayList<ActionType>()
        val drops = ArrayList<ItemStack>()
        var dropsLost = false
    }

    private val dying = IdentityHashMap<LivingEntity, Death>()

    fun register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingDropsEvent::class.java) { event ->
            guard("DeathDrops") {
                val death = dying[event.entity] ?: return@addListener
                if (event.isCanceled) {
                    death.dropsLost = true
                    return@addListener
                }
                event.drops.forEach { death.drops.add(it.item.copy()) }
            }
        }
    }

    @JvmStatic
    fun begin(entity: LivingEntity): Boolean {
        if (entity.level().isClientSide || dying.containsKey(entity)) return false
        dying[entity] = Death()
        return true
    }

    @JvmStatic
    fun end(entity: LivingEntity) {
        val death = dying.remove(entity) ?: return
        for (action in death.actions) {
            if (!death.dropsLost) {
                action.extraData = strip(action.extraData, entity, death.drops)
            }
            ActionQueueService.addToQueue(action)
        }
    }

    fun hold(entity: LivingEntity, action: ActionType): Boolean {
        val death = dying[entity] ?: return false
        death.actions.add(action)
        return true
    }

    private fun strip(data: String?, entity: LivingEntity, drops: List<ItemStack>): String? {
        if (data.isNullOrEmpty()) return data
        val registries = entity.registryAccess()
        val tag = runCatching { TagParser.parseCompoundFully(data) }.getOrNull() ?: return data
        val remaining = drops.filter { !it.isEmpty }.map { it.save(registries) as CompoundTag }.toMutableList()
        val clearedSlots = entity is Mob && clearEmptiedSlots(tag, entity, remaining)
        if (remaining.isEmpty()) return if (clearedSlots) tag.toString() else data
        if (tag.getBooleanOr(CHESTED, false) && remaining.removeIf(::isChest)) {
            tag.putBoolean(CHESTED, false)
        }
        stripCompound(tag, remaining)
        return tag.toString()
    }

    private fun clearEmptiedSlots(tag: CompoundTag, mob: Mob, remaining: MutableList<CompoundTag>): Boolean {
        val equipment = tag.getCompound(EQUIPMENT).orElse(null) ?: return false
        var changed = false
        for (slot in EquipmentSlot.entries) {
            val saved = equipment.getCompound(slot.serializedName).orElse(null) ?: continue
            if (!mob.getItemBySlot(slot).isEmpty) continue
            matches(saved, remaining)
            equipment.remove(slot.serializedName)
            changed = true
        }
        if (equipment.isEmpty) tag.remove(EQUIPMENT)
        return changed
    }

    private fun isChest(tag: CompoundTag) =
        tag.getStringOr("id", "") == Items.CHEST.builtInRegistryHolder().key().location().toString() && tag.getIntOr("count", 1) == 1

    private fun matches(tag: CompoundTag, remaining: MutableList<CompoundTag>): Boolean {
        if (tag.getString("id").isEmpty) return false
        val item = tag.copy().also { it.remove(SLOT) }
        val index = remaining.indexOfFirst { it == item }
        if (index < 0) return false
        remaining.removeAt(index)
        return true
    }

    private fun stripCompound(tag: CompoundTag, remaining: MutableList<CompoundTag>) {
        for (key in tag.keySet().toList()) {
            if (remaining.isEmpty()) return
            when (val child = tag.get(key)) {
                is CompoundTag -> if (matches(child, remaining)) tag.remove(key) else stripCompound(child, remaining)
                is ListTag -> stripList(child, remaining)
                else -> {}
            }
        }
    }

    private fun stripList(list: ListTag, remaining: MutableList<CompoundTag>) {
        var index = 0
        while (index < list.size && remaining.isNotEmpty()) {
            val child = list[index]
            if (child is CompoundTag) {
                if (matches(child, remaining)) {
                    if (child.contains(SLOT)) {
                        list.removeAt(index)
                        continue
                    }
                    list[index] = CompoundTag()
                } else {
                    stripCompound(child, remaining)
                }
            } else if (child is ListTag) {
                stripList(child, remaining)
            }
            index++
        }
    }
}
