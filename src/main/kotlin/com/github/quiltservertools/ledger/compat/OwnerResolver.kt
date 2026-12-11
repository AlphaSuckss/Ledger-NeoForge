package com.github.quiltservertools.ledger.compat

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.actionutils.ActionSearchParams
import com.github.quiltservertools.ledger.database.DatabaseManager
import com.github.quiltservertools.ledger.utility.Negatable
import com.mojang.authlib.GameProfile
import kotlinx.coroutines.launch
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.UUIDUtil
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.IntArrayTag
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.levelgen.structure.BoundingBox
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object OwnerResolver {
    private const val CACHE_MILLIS = 300_000L
    private const val MISS_CACHE_MILLIS = 60_000L
    private const val MAX_TAG_DEPTH = 2
    private const val CLEANUP_MILLIS = 600_000L
    private val ownerWords = listOf("owner", "placer", "placedby")
    private val skippedPackages = listOf("java.", "net.minecraft.", "net.minecraftforge.", "com.mojang.")
    private val fieldCache = ConcurrentHashMap<Class<*>, List<Field>>()
    private val cache = ConcurrentHashMap<Pair<ResourceLocation, Long>, Pair<GameProfile?, Long>>()
    private val known = ConcurrentHashMap<UUID, GameProfile>()
    private val checked = ConcurrentHashMap.newKeySet<UUID>()
    private val missing = ConcurrentHashMap.newKeySet<UUID>()
    private val pending = HashMap<Pair<ResourceLocation, Long>, MutableList<(GameProfile?) -> Unit>>()
    private val pendingOwners = HashMap<Set<UUID>, MutableList<(GameProfile?) -> Unit>>()

    private class TagOwners(val blockEntity: Int, val ids: List<UUID>, val time: Long)

    private val tagOwners = ConcurrentHashMap<Pair<ResourceLocation, Long>, TagOwners>()
    @Volatile
    private var lastCleanup = System.currentTimeMillis()

    private fun cleanup() {
        val now = System.currentTimeMillis()
        if (now - lastCleanup < CLEANUP_MILLIS) return
        lastCleanup = now
        cache.entries.removeIf { now - it.value.second >= CACHE_MILLIS }
        tagOwners.entries.removeIf { now - it.value.time >= CACHE_MILLIS }
        checked.removeIf { !known.containsKey(it) }
        missing.clear()
    }

    private fun isOwnerName(name: String): Boolean {
        val key = name.lowercase().replace("_", "")
        return ownerWords.any { key == it || key == "${it}uuid" || key == "${it}id" }
    }

    fun profile(uuid: UUID): GameProfile? {
        cleanup()
        Ledger.server.playerList.getPlayer(uuid)?.let { return it.gameProfile }
        known[uuid]?.let { return it }
        if (checked.add(uuid)) {
            Ledger.launch {
                try {
                    DatabaseManager.searchPlayers(setOf(GameProfile(uuid, ""))).firstOrNull()?.let {
                        known[uuid] = GameProfile(it.uuid, it.name)
                    }
                } catch (_: Exception) {
                    checked.remove(uuid)
                }
            }
        }
        return null
    }

    private fun ownerFields(type: Class<*>): List<Field> = fieldCache.computeIfAbsent(type) {
        val fields = mutableListOf<Field>()
        var current: Class<*>? = type
        while (current != null && skippedPackages.none { current!!.name.startsWith(it) }) {
            for (field in current.declaredFields) {
                if (Modifier.isStatic(field.modifiers) || !isOwnerName(field.name)) continue
                if (field.type != UUID::class.java && !GameProfile::class.java.isAssignableFrom(field.type)) continue
                try {
                    field.isAccessible = true
                    fields.add(field)
                } catch (_: Exception) {
                }
            }
            current = current.superclass
        }
        fields
    }

    private fun ownerIds(target: Any): List<UUID> = ownerFields(target.javaClass).mapNotNull { field ->
        when (val value = try {
            field.get(target)
        } catch (_: Exception) {
            null
        }) {
            is UUID -> value
            is GameProfile -> value.id
            else -> null
        }
    }

    fun fromObject(target: Any): GameProfile? = ownerIds(target).firstNotNullOfOrNull { profile(it) }

    fun lookupOwner(target: Any, callback: (GameProfile?) -> Unit): Boolean {
        val ids = ownerIds(target).filter { !known.containsKey(it) && it !in missing }.toSet()
        if (ids.isEmpty()) return false
        synchronized(pendingOwners) {
            pendingOwners[ids]?.let {
                it.add(callback)
                return true
            }
            pendingOwners[ids] = mutableListOf(callback)
        }
        Ledger.launch {
            val profile = try {
                DatabaseManager.searchPlayers(ids.map { GameProfile(it, "") }.toSet()).firstOrNull()
                    ?.let { GameProfile(it.uuid, it.name) }
                    .also { if (it == null) missing.addAll(ids) }
            } catch (_: Exception) {
                null
            }
            profile?.let { known[it.id] = it }
            val callbacks = synchronized(pendingOwners) { pendingOwners.remove(ids) } ?: return@launch
            callbacks.forEach { it(profile) }
        }
        return true
    }

    private fun uuidFromTag(tag: Tag): UUID? = when (tag) {
        is IntArrayTag -> if (tag.size == 4) UUIDUtil.uuidFromIntArray(tag.asIntArray) else null
        is StringTag -> try {
            UUID.fromString(tag.asString)
        } catch (_: IllegalArgumentException) {
            null
        }
        is CompoundTag -> listOf("Id", "id", "UUID", "uuid").firstNotNullOfOrNull { key ->
            tag.get(key)?.let { uuidFromTag(it) }
        }
        else -> null
    }

    private fun tagOwnerIds(tag: CompoundTag, into: MutableList<UUID>, depth: Int = 0) {
        for (key in tag.allKeys) {
            val value = tag.get(key) ?: continue
            if (isOwnerName(key)) {
                uuidFromTag(value)?.let { into.add(it) }
            }
            if (value is CompoundTag && depth < MAX_TAG_DEPTH) {
                tagOwnerIds(value, into, depth + 1)
            }
        }
    }

    private fun fromSavedData(blockEntity: BlockEntity): GameProfile? {
        val level = blockEntity.level ?: return null
        val key = level.dimension().location() to blockEntity.blockPos.asLong()
        val identity = System.identityHashCode(blockEntity)
        val now = System.currentTimeMillis()
        val owners = tagOwners[key]?.takeIf { it.blockEntity == identity && now - it.time < CACHE_MILLIS }
            ?: TagOwners(
                identity,
                try {
                    ArrayList<UUID>().also { tagOwnerIds(blockEntity.saveWithoutMetadata(level.registryAccess()), it) }
                } catch (_: Exception) {
                    emptyList()
                },
                now
            ).also { tagOwners[key] = it }
        return owners.ids.firstNotNullOfOrNull { profile(it) }
    }

    fun fromBlockEntity(blockEntity: BlockEntity): GameProfile? {
        fromObject(blockEntity)?.let { return it }
        return fromSavedData(blockEntity)
    }

    fun findMachine(level: Level, target: BlockPos, hint: BlockPos?): BlockPos? {
        val machines = Direction.entries.map { target.relative(it) }.filter { pos ->
            if (!level.isLoaded(pos)) return@filter false
            val type = level.getBlockEntity(pos)?.type ?: return@filter false
            BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type)?.namespace.let {
                it != null && it != ResourceLocation.DEFAULT_NAMESPACE
            }
        }
        if (hint != null && hint in machines) return hint
        return machines.singleOrNull()
    }

    fun resolve(level: Level, pos: BlockPos?, callback: (GameProfile?) -> Unit) {
        if (pos == null) {
            callback(null)
            return
        }
        level.getBlockEntity(pos)?.let { blockEntity ->
            fromBlockEntity(blockEntity)?.let {
                callback(it)
                return
            }
        }

        cleanup()
        val world = level.dimension().location()
        val key = world to pos.asLong()
        val now = System.currentTimeMillis()
        cache[key]?.let { (profile, time) ->
            val maxAge = if (profile == null) MISS_CACHE_MILLIS else CACHE_MILLIS
            if (now - time < maxAge) {
                callback(profile)
                return
            }
        }

        synchronized(pending) {
            pending[key]?.let {
                it.add(callback)
                return
            }
            pending[key] = mutableListOf(callback)
        }

        Ledger.launch {
            val profile = try {
                val params = ActionSearchParams.build {
                    bounds = BoundingBox(pos)
                    actions = mutableSetOf(Negatable.allow("block-place"))
                    worlds = mutableSetOf(Negatable.allow(world))
                }
                DatabaseManager.searchPage(params, 1).firstOrNull { it.sourceProfile != null }?.sourceProfile
            } catch (_: Exception) {
                null
            }
            cache[key] = profile to System.currentTimeMillis()
            val callbacks = synchronized(pending) { pending.remove(key) } ?: return@launch
            callbacks.forEach { it(profile) }
        }
    }
}
