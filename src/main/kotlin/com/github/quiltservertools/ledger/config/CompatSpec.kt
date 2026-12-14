package com.github.quiltservertools.ledger.config

import com.uchuhimo.konf.ConfigSpec

object CompatSpec : ConfigSpec() {
    val carryOn by optional(true)
    val fakePlayers by optional(true)
    val ignoreFakePlayers by optional(false)
    val create by optional(true)
    val ftbChunks by optional(true)
    val openPartiesAndClaims by optional(true)
    val portableMobs by optional(true)
    val virtualContainers by optional(true)
    val virtualContainerMods by optional(listOf("sophisticatedstorage", "sophisticatedbackpacks"))
    val tensura by optional(true)
}
