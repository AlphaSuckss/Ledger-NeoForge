package com.github.quiltservertools.ledger.config

import com.github.quiltservertools.ledger.logWarn
import com.uchuhimo.konf.ConfigSpec
import com.uchuhimo.konf.Item
import net.minecraft.resources.ResourceLocation

object LedgerSettings {
    private const val DEFAULT_BATCH_SIZE = 1000
    private const val DEFAULT_BATCH_DELAY = 10
    private const val DEFAULT_QUEUE_WARNING = 250_000

    private val flagSpecs: List<ConfigSpec> = listOf(ActionsSpec, CompatSpec, NetworkingSpec, DatabaseSpec)

    @Volatile
    private var flags: Map<Item<*>, Boolean> = emptyMap()

    @Volatile
    var typeBlacklist: Set<String> = emptySet()
        private set

    @Volatile
    var worldBlacklist: Set<ResourceLocation> = emptySet()
        private set

    @Volatile
    var objectBlacklist: Set<ResourceLocation> = emptySet()
        private set

    @Volatile
    var sourceBlacklist: Set<String> = emptySet()
        private set

    @Volatile
    var containerBlacklist: Set<String> = emptySet()
        private set

    @Volatile
    var virtualContainerMods: Set<String> = emptySet()
        private set

    @Volatile
    var batchSize: Int = DEFAULT_BATCH_SIZE
        private set

    @Volatile
    var batchDelay: Int = DEFAULT_BATCH_DELAY
        private set

    @Volatile
    var queueWarningSize: Int = DEFAULT_QUEUE_WARNING
        private set

    fun refresh() {
        try {
            val loaded = HashMap<Item<*>, Boolean>()
            for (spec in flagSpecs) {
                for (item in spec.items) {
                    val value = runCatching { config[item] }.getOrNull()
                    if (value is Boolean) loaded[item] = value
                }
            }
            flags = loaded
            typeBlacklist = HashSet(config[ActionsSpec.typeBlacklist])
            worldBlacklist = HashSet(config[ActionsSpec.worldBlacklist])
            objectBlacklist = HashSet(config[ActionsSpec.objectBlacklist])
            sourceBlacklist = HashSet(config[ActionsSpec.sourceBlacklist])
            containerBlacklist = HashSet(config[ActionsSpec.containerBlacklist])
            virtualContainerMods = HashSet(config[CompatSpec.virtualContainerMods])
            batchSize = config[DatabaseSpec.batchSize].coerceAtLeast(1)
            batchDelay = config[DatabaseSpec.batchDelay].coerceAtLeast(0)
            queueWarningSize = config[DatabaseSpec.queueWarningSize]
        } catch (e: Exception) {
            logWarn("Could not read the Ledger config, keeping the previous settings", e)
        }
    }

    fun flag(item: Item<Boolean>): Boolean = flags[item] ?: config[item]

    fun isTargetBlacklisted(
        type: String,
        objectId: ResourceLocation,
        oldObjectId: ResourceLocation,
        world: ResourceLocation?
    ): Boolean = typeBlacklist.contains(type) ||
        objectBlacklist.isNotEmpty() && (objectBlacklist.contains(objectId) || objectBlacklist.contains(oldObjectId)) ||
        world != null && worldBlacklist.contains(world)

    fun isBlacklisted(
        type: String,
        objectId: ResourceLocation,
        oldObjectId: ResourceLocation,
        source: String,
        world: ResourceLocation?
    ): Boolean = isTargetBlacklisted(type, objectId, oldObjectId, world) || sourceBlacklist.contains(source)
}
