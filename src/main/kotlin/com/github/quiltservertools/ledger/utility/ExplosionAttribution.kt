package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.config.ActionsSpec
import com.github.quiltservertools.ledger.config.LedgerSettings
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Explosion

interface SourceNamed {
    var ledgerSource: String?
}

object ExplosionAttribution {
    private var dispensing = 0
    private var blockSource: String? = null
    private var blockPlayer: Player? = null
    private var chainSource: String? = null
    private var lastExplosion: Explosion? = null
    private var lastSource: String = Sources.EXPLOSION
    private var lastPlayer: Player? = null

    private fun enabled() = LedgerSettings.flag(ActionsSpec.trackExplosionIgniters)

    @JvmStatic
    fun startDispensing() {
        dispensing++
    }

    @JvmStatic
    fun stopDispensing() {
        if (dispensing > 0) dispensing--
    }

    @JvmStatic
    fun startBlockExplosion(source: String, player: Player?) {
        forget()
        blockSource = source
        blockPlayer = player
    }

    @JvmStatic
    fun stopBlockExplosion() {
        forget()
        blockSource = null
        blockPlayer = null
    }

    @JvmStatic
    fun startChain(explosion: Explosion) {
        forget()
        chainSource = (explosion.directSourceEntity as? SourceNamed)?.ledgerSource
    }

    @JvmStatic
    fun stopChain() {
        forget()
        chainSource = null
    }

    @JvmStatic
    fun sourceForUnownedTnt(): String? = if (dispensing > 0) Sources.DISPENSER else chainSource

    private fun forget() {
        lastExplosion = null
        lastPlayer = null
    }

    private fun attribute(explosion: Explosion) {
        if (explosion === lastExplosion) return
        lastSource = findSource(explosion)
        lastPlayer = findPlayer(explosion)
        lastExplosion = explosion
    }

    @JvmStatic
    fun player(explosion: Explosion): Player? {
        attribute(explosion)
        return lastPlayer
    }

    @JvmStatic
    fun source(explosion: Explosion): String {
        attribute(explosion)
        return lastSource
    }

    private fun findPlayer(explosion: Explosion): Player? {
        val direct = explosion.directSourceEntity
        val indirect = explosion.indirectSourceEntity
        if (enabled()) {
            if (blockSource != null) return blockPlayer
            (direct as? PlayerCausable)?.causingPlayer?.let { return it }
        }
        (indirect as? PlayerCausable)?.causingPlayer?.let { return it }
        return indirect as? Player
    }

    private fun findSource(explosion: Explosion): String {
        val direct = explosion.directSourceEntity
        if (enabled()) {
            blockSource?.let { return it }
            (direct as? SourceNamed)?.ledgerSource?.let { return it }
        }
        return if (direct != null && direct !is Player) MobGriefing.source(direct) else Sources.EXPLOSION
    }
}

object MobGriefing {
    @JvmStatic
    fun enabled() = LedgerSettings.flag(ActionsSpec.trackMobGriefing)

    @JvmStatic
    fun source(entity: Entity): String = BuiltInRegistries.ENTITY_TYPE.getKey(entity.type).path
}
