package com.github.quiltservertools.ledger.api

import com.uchuhimo.konf.ConfigSpec
import net.minecraft.resources.ResourceLocation

interface LedgerExtension {
    fun getIdentifier(): ResourceLocation

    fun getConfigSpecs(): List<ConfigSpec>
}
