package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.Ledger
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object PlayerNames {
    private val ids = ConcurrentHashMap<String, UUID>()

    fun remember(uuid: UUID, name: String) {
        ids[name.lowercase(Locale.ROOT)] = uuid
    }

    fun id(name: String): UUID? = Ledger.server.playerList.getPlayerByName(name)?.uuid
        ?: ids[name.lowercase(Locale.ROOT)]
}
