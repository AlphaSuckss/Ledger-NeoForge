package com.github.quiltservertools.ledger.compat

import com.github.quiltservertools.ledger.compat.carryon.CarryOnPickupActionType
import com.github.quiltservertools.ledger.compat.carryon.CarryOnPlaceActionType
import com.github.quiltservertools.ledger.compat.create.ContraptionMoveActionType
import com.github.quiltservertools.ledger.compat.create.CreateCompat
import com.github.quiltservertools.ledger.compat.portablemobs.PortableMobsCaptureActionType
import com.github.quiltservertools.ledger.compat.portablemobs.PortableMobsReleaseActionType
import com.github.quiltservertools.ledger.compat.storage.VirtualContainers
import com.github.quiltservertools.ledger.compat.storage.VirtualItemInsertActionType
import com.github.quiltservertools.ledger.compat.storage.VirtualItemRemoveActionType
import com.github.quiltservertools.ledger.compat.tensura.TensuraActionType
import com.github.quiltservertools.ledger.compat.tensura.TensuraCompat
import com.github.quiltservertools.ledger.config.LedgerSettings
import com.github.quiltservertools.ledger.logInfo
import com.github.quiltservertools.ledger.logWarn
import com.github.quiltservertools.ledger.registry.ActionRegistry
import com.github.quiltservertools.ledger.utility.guard
import com.uchuhimo.konf.Item
import net.neoforged.fml.ModList
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.tick.ServerTickEvent
import java.util.concurrent.ConcurrentHashMap

object Compat {
    const val CARRY_ON = "carryon"
    const val CREATE = "create"
    const val FTB_CHUNKS = "ftbchunks"
    const val OPEN_PARTIES = "openpartiesandclaims"
    const val PORTABLE_MOBS = "portablemobs"
    const val TENSURA = "tensura"

    private val loaded = ConcurrentHashMap<String, Boolean>()

    fun isLoaded(modId: String): Boolean = loaded.getOrPut(modId) { ModList.get()?.isLoaded(modId) == true }

    fun enabled(modId: String, toggle: Item<Boolean>): Boolean = isLoaded(modId) && LedgerSettings.flag(toggle)

    fun init() {
        ActionRegistry.registerActionType { VirtualItemInsertActionType() }
        ActionRegistry.registerActionType { VirtualItemRemoveActionType() }
        VirtualContainers.register()

        if (isLoaded(CARRY_ON)) {
            ActionRegistry.registerActionType { CarryOnPickupActionType() }
            ActionRegistry.registerActionType { CarryOnPlaceActionType() }
            logInfo("Carry On compat active")
        }
        if (isLoaded(CREATE)) {
            ActionRegistry.registerActionType { ContraptionMoveActionType() }
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre::class.java) { guard("Compat") { CreateCompat.clear() } }
            logInfo("Create compat active")
        }
        if (isLoaded(FTB_CHUNKS)) logInfo("FTB Chunks compat active")
        if (isLoaded(OPEN_PARTIES)) logInfo("Open Parties and Claims compat active")
        if (isLoaded(PORTABLE_MOBS)) {
            ActionRegistry.registerActionType { PortableMobsCaptureActionType() }
            ActionRegistry.registerActionType { PortableMobsReleaseActionType() }
            logInfo("Portable Mobs compat active")
        }
        if (isLoaded(TENSURA)) {
            ActionRegistry.registerActionType { TensuraActionType() }
            try {
                TensuraCompat.register()
                logInfo("Tensura compat active")
            } catch (e: Throwable) {
                logWarn("Tensura compat failed to start", e)
            }
        }
    }
}
