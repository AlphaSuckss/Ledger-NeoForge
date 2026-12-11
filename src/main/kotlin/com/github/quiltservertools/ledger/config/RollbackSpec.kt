package com.github.quiltservertools.ledger.config

import com.uchuhimo.konf.ConfigSpec

object RollbackSpec : ConfigSpec() {
    val actionsPerTick by required<Int>()
    val progressIntervalTicks by required<Int>()
    val progressDisplay by required<String>()
    val confirmTimeoutSeconds by required<Int>()
    val sampleLines by required<Int>()
    val maxActions by optional(200_000)
    val tickBudgetMillis by optional(20)
}
