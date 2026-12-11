package com.github.quiltservertools.ledger.compat.claims

object ClaimNames {
    fun clean(name: String) = name.replace("\"", "").trim()

    fun normalize(name: String) = clean(name).lowercase().replace(" ", "").replace("_", "")

    fun display(name: String) = clean(name).replace(' ', '_')
}
