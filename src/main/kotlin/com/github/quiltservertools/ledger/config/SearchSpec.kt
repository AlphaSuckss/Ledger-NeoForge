package com.github.quiltservertools.ledger.config

import com.uchuhimo.konf.Config
import com.uchuhimo.konf.ConfigSpec
import java.time.ZoneId

@Suppress("MagicNumber")
object SearchSpec : ConfigSpec() {
    val pageSize by required<Int>()
    val purgePermissionLevel by required<Int>()
    val timeZone by required<ZoneId>()
    val maxSearchRadius by optional<Int>(100)
    val maxRange by optional<Int?>(null)
    val queryTimeoutSeconds by required<Int>()
}

fun Config.maxSearchRadius(): Int = this[SearchSpec.maxRange] ?: this[SearchSpec.maxSearchRadius]
