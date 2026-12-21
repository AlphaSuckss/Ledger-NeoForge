package com.github.quiltservertools.ledger.compat

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.compat.create.CreateCompat
import com.github.quiltservertools.ledger.config.CompatSpec
import com.github.quiltservertools.ledger.config.LedgerSettings
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.google.common.collect.MapMaker
import com.mojang.authlib.GameProfile
import net.neoforged.neoforge.common.util.FakePlayer
import java.lang.ref.WeakReference

object FakePlayerCompat {
    private const val PREFIX = "fake:"
    private const val MAX_SOURCE_LENGTH = 30
    private val players: MutableMap<GameProfile, WeakReference<FakePlayer>> = MapMaker().weakKeys().makeMap()

    @JvmStatic
    fun register(player: FakePlayer) {
        players[player.gameProfile] = WeakReference(player)
    }

    fun sourceName(player: FakePlayer): String {
        val name = player.gameProfile.name?.takeIf { it.isNotBlank() } ?: player.javaClass.simpleName
        return (PREFIX + name.replace(' ', '_')).take(MAX_SOURCE_LENGTH)
    }

    fun isFake(profile: GameProfile): Boolean = players[profile]?.get() != null

    private fun isRealPlayer(profile: GameProfile): Boolean {
        val online = Ledger.server.playerList.getPlayer(profile.id) ?: return false
        return online !is FakePlayer && online.gameProfile === profile
    }

    fun intercept(action: ActionType): Boolean {
        val profile = action.sourceProfile ?: return false
        val player = players[profile]?.get() ?: return false
        if (isRealPlayer(profile)) return false
        if (LedgerSettings.flag(CompatSpec.ignoreFakePlayers)) return true

        action.sourceProfile = null
        if (!LedgerSettings.flag(CompatSpec.fakePlayers)) {
            action.sourceName = sourceName(player)
            ActionQueueService.addResolved(action)
            return true
        }

        val create = CreateCompat.isCreateFakePlayer(player)
        val fallback = if (create) CreateCompat.fakePlayerSource(player) else sourceName(player)
        val finish = { found: GameProfile? ->
            val owner = found?.takeUnless { isFake(it) && !isRealPlayer(it) }
            action.sourceProfile = owner
            action.sourceName = if (create && owner != null) CreateCompat.SOURCE else fallback
            ActionQueueService.addResolved(action)
        }

        OwnerResolver.fromObject(player)?.let {
            finish(it)
            return true
        }
        if (OwnerResolver.lookupOwner(player) { finish(it) }) return true
        val level = player.serverLevel()
        val machine = if (action.world == null || action.world == level.dimension().location()) {
            OwnerResolver.findMachine(level, action.pos, player.blockPosition())
        } else {
            null
        }
        OwnerResolver.resolve(level, machine) { finish(it) }
        return true
    }
}
