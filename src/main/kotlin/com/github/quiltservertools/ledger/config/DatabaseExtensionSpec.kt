package com.github.quiltservertools.ledger.config

import com.github.quiltservertools.ledger.database.DatabaseType
import com.uchuhimo.konf.ConfigSpec
import java.util.concurrent.TimeUnit

@Suppress("MagicNumber")
object DatabaseExtensionSpec : ConfigSpec("database_extensions") {
    val database by optional(DatabaseType.SQLITE, "database")
    val url by optional("localhost:3306/ledger", "url")
    val userName by optional("", "username")
    val password by optional("", "password")
    val properties by optional(listOf<String>(), "properties")
    val maxPoolSize by optional(10, "maxPoolSize")
    val connectionTimeout by optional(60000L, "connectionTimeout")
    val maxLifetime by optional(TimeUnit.MINUTES.toMillis(30), "maxLifetime")
}
