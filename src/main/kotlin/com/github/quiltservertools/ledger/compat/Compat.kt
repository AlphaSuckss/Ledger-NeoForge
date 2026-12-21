package com.github.quiltservertools.ledger.compat

import com.github.quiltservertools.ledger.compat.carryon.CarryOnPickupActionType
import com.github.quiltservertools.ledger.compat.carryon.CarryOnPlaceActionType
import com.github.quiltservertools.ledger.compat.create.ContraptionMoveActionType
import com.github.quiltservertools.ledger.compat.create.CreateCompat
import com.github.quiltservertools.ledger.compat.storage.VirtualContainers
import com.github.quiltservertools.ledger.compat.storage.VirtualItemInsertActionType
import com.github.quiltservertools.ledger.compat.storage.VirtualItemRemoveActionType
import com.github.quiltservertools.ledger.config.LedgerSettings
import com.github.quiltservertools.ledger.logInfo
import com.github.quiltservertools.ledger.platform.listen
import com.github.quiltservertools.ledger.registry.ActionRegistry
import com.github.quiltservertools.ledger.utility.guard
import com.uchuhimo.konf.Item
import net.minecraftforge.event.TickEvent
import net.minecraftforge.fml.ModList
import java.util.concurrent.ConcurrentHashMap

object Compat {
    const val CARRY_ON = "carryon"
    const val CREATE = "create"
    const val FTB_CHUNKS = "ftbchunks"
    const val OPEN_PARTIES = "openpartiesandclaims"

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
            listen<TickEvent.ServerTickEvent> { guard("Compat") { if (it.phase == TickEvent.Phase.START) CreateCompat.clear() } }
            logInfo("Create compat active")
        }
        if (isLoaded(FTB_CHUNKS)) logInfo("FTB Chunks compat active")
        if (isLoaded(OPEN_PARTIES)) logInfo("Open Parties and Claims compat active")
    }
}
