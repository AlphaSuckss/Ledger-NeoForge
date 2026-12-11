package com.github.quiltservertools.ledger.database

import com.github.quiltservertools.ledger.config.DatabaseExtensionSpec
import com.uchuhimo.konf.Config
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.sqlite.SQLiteConfig
import org.sqlite.SQLiteDataSource
import java.nio.file.Path
import javax.sql.DataSource
import kotlin.io.path.pathString

private val MYSQL_PROPERTIES = mapOf(
    "rewriteBatchedStatements" to "true",
    "cachePrepStmts" to "true",
    "prepStmtCacheSize" to "250",
    "prepStmtCacheSqlLimit" to "2048",
    "useServerPrepStmts" to "true",
    "cacheCallableStmts" to "true",
    "cacheResultSetMetadata" to "true",
    "cacheServerConfiguration" to "true",
    "useLocalSessionState" to "true",
    "elideSetAutoCommits" to "true",
    "alwaysSendSetIsolation" to "false",
    "useJDBCCompliantTimezoneShift" to "true",
    "useLegacyDatetimeCode" to "false",
    "serverTimezone" to "UTC",
)

private const val SQLITE_CACHE_KIB = -32_768
private const val SQLITE_BUSY_MILLIS = 30_000
private const val SQLITE_JOURNAL_LIMIT = 64L * 1024 * 1024
internal const val SQLITE_READERS = 2

private fun sqlitePool(savePath: Path, name: String, size: Int): DataSource = HikariDataSource(
    HikariConfig().apply {
        poolName = name
        dataSource = SQLiteDataSource(
            SQLiteConfig().apply {
                setJournalMode(SQLiteConfig.JournalMode.WAL)
                setSynchronous(SQLiteConfig.SynchronousMode.NORMAL)
                setTempStore(SQLiteConfig.TempStore.MEMORY)
                setCacheSize(SQLITE_CACHE_KIB)
                setBusyTimeout(SQLITE_BUSY_MILLIS)
                setJournalSizeLimit(SQLITE_JOURNAL_LIMIT.toInt())
            }
        ).apply {
            url = "jdbc:sqlite:${savePath.resolve("ledger.sqlite").pathString}"
        }
        maximumPoolSize = size
        minimumIdle = 1
        connectionTimeout = SQLITE_BUSY_MILLIS.toLong()
    }
)

enum class DatabaseType(val singleConnection: Boolean = false) {
    SQLITE(true) {
        override fun createDataSource(config: Config, savePath: Path): DataSource =
            sqlitePool(savePath, "Ledger", 1)

        override fun createReadDataSource(config: Config, savePath: Path): DataSource =
            sqlitePool(savePath, "Ledger Reader", SQLITE_READERS)
    },
    H2 {
        override fun createDataSource(config: Config, savePath: Path): DataSource = pool(
            config,
            "org.h2.Driver",
            "jdbc:h2:${savePath.resolve("ledger.h2").toAbsolutePath().pathString};MODE=MySQL;TRACE_LEVEL_FILE=0",
            mapOf(),
            false
        )
    },
    MYSQL {
        override fun createDataSource(config: Config, savePath: Path): DataSource = pool(
            config,
            "com.mysql.cj.jdbc.Driver",
            "jdbc:mysql://${config[DatabaseExtensionSpec.url]}",
            MYSQL_PROPERTIES
        )
    },
    MARIADB {
        override fun createDataSource(config: Config, savePath: Path): DataSource = pool(
            config,
            "org.mariadb.jdbc.Driver",
            "jdbc:mariadb://${config[DatabaseExtensionSpec.url]}",
            MYSQL_PROPERTIES
        )
    },
    POSTGRESQL {
        override fun createDataSource(config: Config, savePath: Path): DataSource = pool(
            config,
            "org.postgresql.Driver",
            "jdbc:postgresql://${config[DatabaseExtensionSpec.url]}",
            mapOf("reWriteBatchedInserts" to "true")
        )
    };

    abstract fun createDataSource(config: Config, savePath: Path): DataSource

    open fun createReadDataSource(config: Config, savePath: Path): DataSource? = null

    protected fun pool(
        config: Config,
        driver: String,
        url: String,
        properties: Map<String, String>,
        login: Boolean = true
    ): DataSource = HikariDataSource(
        HikariConfig().apply {
            poolName = "Ledger"
            driverClassName = driver
            jdbcUrl = url
            if (login) {
                username = config[DatabaseExtensionSpec.userName]
                password = config[DatabaseExtensionSpec.password]
            }
            maximumPoolSize = config[DatabaseExtensionSpec.maxPoolSize]
            connectionTimeout = config[DatabaseExtensionSpec.connectionTimeout]
            maxLifetime = config[DatabaseExtensionSpec.maxLifetime]
            properties.forEach { (key, value) -> addDataSourceProperty(key, value) }
            config[DatabaseExtensionSpec.properties].forEach {
                require('=' in it) { "Database property \"$it\" must be written as key=value" }
                addDataSourceProperty(it.substringBefore('=').trim(), it.substringAfter('=').trim())
            }
        }
    )
}
