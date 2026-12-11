package com.github.quiltservertools.ledger.api

import com.uchuhimo.konf.ConfigSpec
import net.minecraft.resources.Identifier

interface LedgerExtension {
    fun getIdentifier(): Identifier

    fun getConfigSpecs(): List<ConfigSpec>
}
