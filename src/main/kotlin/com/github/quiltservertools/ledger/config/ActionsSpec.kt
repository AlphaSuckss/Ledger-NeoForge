package com.github.quiltservertools.ledger.config

import com.uchuhimo.konf.ConfigSpec
import net.minecraft.resources.ResourceLocation

object ActionsSpec : ConfigSpec() {
    val typeBlacklist by required<List<String>>()
    val worldBlacklist by required<List<ResourceLocation>>()
    val objectBlacklist by required<List<ResourceLocation>>()
    val sourceBlacklist by required<List<String>>()

    val trackPlayerDeaths by optional(true)
    val trackMobKills by optional(true)
    val trackSpawnEggs by optional(true)
    val trackTaming by optional(true)
    val trackPetDeaths by optional(true)
    val trackExplosionIgniters by optional(true)
    val trackMobGriefing by optional(true)
    val containerBlacklist by optional<List<String>>(listOf())
    val trackSignEdits by optional(true)
    val trackBookEdits by optional(true)
    val trackMultiBlocks by optional(true)
    val trackPistons by optional(false)
    val trackFluidSolidify by optional(true)
    val trackFarmlandTrample by optional(true)
    val trackDispensers by optional(true)
    val trackContainerSpill by optional(true)
    val trackFireSpread by optional(true)
    val trackFluidFlow by optional(true)
}
