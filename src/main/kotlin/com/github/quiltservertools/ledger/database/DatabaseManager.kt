package com.github.quiltservertools.ledger.database

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.actionutils.ActionSearchParams
import com.github.quiltservertools.ledger.actionutils.Preview
import com.github.quiltservertools.ledger.actionutils.SearchResults
import com.github.quiltservertools.ledger.config.DatabaseExtensionSpec
import com.github.quiltservertools.ledger.config.DatabaseSpec
import com.github.quiltservertools.ledger.config.SearchSpec
import com.github.quiltservertools.ledger.config.config
import com.github.quiltservertools.ledger.config.getDatabasePath
import com.github.quiltservertools.ledger.logInfo
import com.github.quiltservertools.ledger.logWarn
import com.github.quiltservertools.ledger.registry.ActionRegistry
import com.github.quiltservertools.ledger.utility.Negatable
import com.github.quiltservertools.ledger.utility.LedgerThreads
import com.github.quiltservertools.ledger.utility.PlayerNames
import com.github.quiltservertools.ledger.utility.PlayerResult
import com.google.common.cache.Cache
import com.mojang.authlib.GameProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.ChunkPos
import org.jetbrains.exposed.dao.Entity
import org.jetbrains.exposed.dao.EntityClass
import org.jetbrains.exposed.dao.IntEntityClass
import org.jetbrains.exposed.dao.id.EntityID
import org.jetbrains.exposed.dao.id.IntIdTable
import org.jetbrains.exposed.sql.AndOp
import org.jetbrains.exposed.sql.Between
import org.jetbrains.exposed.sql.Column
import org.jetbrains.exposed.sql.JoinType
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.Op
import org.jetbrains.exposed.sql.OrOp
import org.jetbrains.exposed.sql.Query
import org.jetbrains.exposed.sql.QueryBuilder
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inSubQuery
import org.jetbrains.exposed.sql.SqlExpressionBuilder.lessEq
import org.jetbrains.exposed.sql.SqlLogger
import org.jetbrains.exposed.sql.Transaction
import org.jetbrains.exposed.sql.Union
import org.jetbrains.exposed.sql.addLogger
import org.jetbrains.exposed.sql.alias
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.andWhere
import org.jetbrains.exposed.sql.batchInsert
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.intLiteral
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.orWhere
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.statements.StatementContext
import org.jetbrains.exposed.sql.statements.expandArgs
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.vendors.H2Dialect
import org.jetbrains.exposed.sql.vendors.MysqlDialect
import org.jetbrains.exposed.sql.vendors.SQLiteDialect
import org.jetbrains.exposed.sql.vendors.currentDialect
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Function
import javax.sql.DataSource
import kotlin.coroutines.CoroutineContext
import kotlin.math.ceil

const val MAX_QUERY_RETRIES = 10
const val MIN_RETRY_DELAY = 1000L
const val MAX_RETRY_DELAY = 300_000L
const val MAX_IDS_PER_STATEMENT = 1000
private const val OR_GROUP_SIZE = 8
private const val SEARCH_CHUNK_ROWS = 1000
private const val FETCH_SIZE = 1000
private const val MAX_CACHED_IDENTIFIERS = 65_536
private const val SEARCH_STATE_MILLIS = 120_000L
private const val MAX_SEARCH_STATES = 512
private const val PURGE_CHUNK_ROWS = 10_000
private const val MIN_ANALYZE_ROWS = 10_000L
private const val STALE_STATS_FACTOR = 10
private const val MILLIS_PER_SECOND = 1000

object DatabaseManager {
    private lateinit var database: Database
    private lateinit var readDatabase: Database
    val databaseType: String
        get() = database.dialect.name

    private val cache = DatabaseCacheService
    private var databaseContext: CoroutineContext = Dispatchers.IO + CoroutineName("Ledger Database")
    private var readContext: CoroutineContext = Dispatchers.IO + CoroutineName("Ledger Database Reader")

    private var ownDataSource: DataSource? = null
    private var ownReadSource: DataSource? = null
    private val isH2 get() = database.dialect is H2Dialect

    fun setup(dataSource: DataSource?) {
        if (dataSource == null) {
            val type = config[DatabaseExtensionSpec.database]
            val path = config.getDatabasePath()
            val source = type.createDataSource(config, path)
            ownDataSource = source
            database = Database.connect(source)
            readDatabase = database
            if (type.singleConnection) {
                databaseContext = LedgerThreads.dispatcher("Ledger Database", 1)
            }
            type.createReadDataSource(config, path)?.let { reader ->
                ownReadSource = reader
                readDatabase = Database.connect(reader)
                readContext = LedgerThreads.dispatcher("Ledger Database Reader", SQLITE_READERS)
            }
        } else {
            database = Database.connect(dataSource)
            readDatabase = database
        }
        TransactionManager.defaultDatabase = database
        QueryGuard.start()
    }

    fun close() {
        (ownReadSource as? AutoCloseable)?.close()
        ownReadSource = null
        (ownDataSource as? AutoCloseable)?.close()
        ownDataSource = null
    }

    fun ensureTables() = transaction {
        logSql()
        val tables = arrayOf(
            Tables.Players,
            Tables.Actions,
            Tables.ActionIdentifiers,
            Tables.ObjectIdentifiers,
            Tables.Sources,
            Tables.Worlds
        )
        db.dialect.resetCaches()
        val timeIndexExists = currentDialect.tableExists(Tables.Actions) && hasTimeIndex()
        timeIndexMissing = !timeIndexExists
        val deferred = if (timeIndexExists) emptySet() else SchemaUtils.createIndex(Tables.Actions.timeIndex).toSet()
        val unchanged = unchangedColumnStatements()
        SchemaUtils.statementsRequiredToActualizeScheme(*tables, withLogs = false)
            .filterNot { it in deferred || unchanged(it) }
            .forEach { exec(it) }
        commit()
        db.dialect.resetCaches()
        widenTextColumns()
        logInfo("Tables created")
    }

    private val modifyColumn = Regex("""ALTER TABLE `?(\w+)`? MODIFY COLUMN `?(\w+)`? (\w+) (NOT )?NULL""", RegexOption.IGNORE_CASE)

    private fun Transaction.unchangedColumnStatements(): (String) -> Boolean {
        if (db.dialect !is MysqlDialect) return { false }
        val columns = HashMap<String, Pair<String, Boolean>>()
        exec(
            "SELECT TABLE_NAME, COLUMN_NAME, DATA_TYPE, IS_NULLABLE FROM information_schema.COLUMNS " +
                "WHERE TABLE_SCHEMA = DATABASE()"
        ) { result ->
            while (result.next()) {
                val key = "${result.getString(1)}.${result.getString(2)}".lowercase()
                columns[key] = result.getString(3).lowercase() to result.getString(4).equals("YES", true)
            }
        }
        return { statement ->
            val match = modifyColumn.matchEntire(statement.trim())
            val current = match?.let { columns["${it.groupValues[1]}.${it.groupValues[2]}".lowercase()] }
            current != null && current.first == match.groupValues[3].lowercase() &&
                current.second == match.groupValues[4].isEmpty()
        }
    }

    private fun Transaction.widenTextColumns() {
        if (db.dialect !is MysqlDialect) return
        val table = Tables.Actions.nameInDatabaseCase()
        val columns = listOf(Tables.Actions.blockState, Tables.Actions.oldBlockState, Tables.Actions.extraData)
            .map { it.name }
        val types = HashMap<String, String>()
        exec(
            "SELECT COLUMN_NAME, DATA_TYPE FROM information_schema.COLUMNS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '$table'"
        ) { result ->
            while (result.next()) types[result.getString(1).lowercase()] = result.getString(2).lowercase()
        }
        for (column in columns) {
            val type = types[column] ?: continue
            if (type == "longtext") continue
            logInfo("Widening $table.$column from $type to LONGTEXT")
            exec("ALTER TABLE $table MODIFY COLUMN $column LONGTEXT NULL")
        }
    }

    suspend fun setupCache() {
        execute {
            Tables.ActionIdentifier.all().forEach {
                cache.actionIdentifierKeys.put(it.identifier, it.id.value)
            }
            Tables.World.all().forEach {
                cache.worldIdentifierKeys.put(it.identifier, it.id.value)
            }
            Tables.ObjectIdentifier.all().forEach {
                cache.objectIdentifierKeys.put(it.identifier, it.id.value)
            }
            Tables.Source.all().forEach {
                cache.sourceKeys.put(it.name, it.id.value)
            }
            Tables.Players.select(Tables.Players.playerId, Tables.Players.playerName)
                .orderBy(Tables.Players.lastJoin, SortOrder.ASC)
                .forEach { PlayerNames.remember(it[Tables.Players.playerId], it[Tables.Players.playerName]) }
        }
    }

    suspend fun autoPurge() {
        val days = config[DatabaseSpec.autoPurgeDays]
        if (days <= 0) return
        val cutoff = Instant.now().minus(days.toLong(), ChronoUnit.DAYS)
        logInfo("Purging actions older than $days days")
        val deleted = deleteInChunks { Tables.Actions.timestamp lessEq cutoff }
        logInfo("Successfully purged $deleted actions")
    }

    private fun Transaction.hasTimeIndex(): Boolean =
        currentDialect.existingIndices(Tables.Actions)[Tables.Actions].orEmpty().any { index ->
            index.columns.singleOrNull()?.name == Tables.Actions.timestamp.name
        }

    @Volatile
    private var timeIndexMissing = false

    suspend fun addMissingIndexes() {
        addTimeIndex()
        analyzeSqlite()
    }

    private suspend fun analyzeSqlite() {
        if (database.dialect !is SQLiteDialect) return
        val current = execute {
            var hasStats = false
            exec("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'sqlite_stat1'") { hasStats = it.next() }
            var counted = 0L
            if (hasStats) {
                exec("SELECT stat FROM sqlite_stat1 WHERE tbl = '${Tables.Actions.nameInDatabaseCase()}' LIMIT 1") {
                    if (it.next()) counted = it.getString(1)?.substringBefore(' ')?.toLongOrNull() ?: 0L
                }
            }
            var rows = 0L
            exec("SELECT MAX(id) FROM ${Tables.Actions.nameInDatabaseCase()}") { if (it.next()) rows = it.getLong(1) }
            rows < MIN_ANALYZE_ROWS || rows < counted * STALE_STATS_FACTOR
        }
        if (current) return
        logInfo("Collecting index statistics, this can take a while on a big database")
        val started = System.currentTimeMillis()
        try {
            execute(1) { exec("ANALYZE") }
            logInfo("Collected index statistics in ${(System.currentTimeMillis() - started) / MILLIS_PER_SECOND}s")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logWarn("Could not collect index statistics", e)
        }
    }

    private suspend fun addTimeIndex() {
        if (!timeIndexMissing) return
        logInfo("Adding an index on action times, this can take a while on a big database")
        val started = System.currentTimeMillis()
        try {
            execute(1) {
                SchemaUtils.createIndex(Tables.Actions.timeIndex).forEach { exec(it) }
                db.dialect.resetCaches()
            }
            timeIndexMissing = false
            logInfo("Added the action time index in ${(System.currentTimeMillis() - started) / MILLIS_PER_SECOND}s")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logWarn("Could not add the action time index", e)
        }
    }

    suspend fun searchActions(params: ActionSearchParams, page: Int): SearchResults = read {
        selectActionsSearch(params, page)
    }

    suspend fun searchPage(params: ActionSearchParams, page: Int): List<ActionType> = read {
        selectPage(params, page, 1)
    }

    suspend fun forEachSearchChunk(
        params: ActionSearchParams,
        fromPage: Int,
        toPage: Int,
        consumer: (List<ActionType>) -> Unit
    ) {
        if (toPage < fromPage) return
        val pageSize = config[SearchSpec.pageSize]
        var remaining = (toPage - fromPage + 1).toLong() * pageSize
        var first = true
        var lastId: Int? = null
        while (remaining > 0) {
            val take = minOf(remaining, SEARCH_CHUNK_ROWS.toLong()).toInt()
            val chunk = read {
                val after = lastId
                if (first) {
                    selectRows(params, take, fromPage)
                } else {
                    getActionsFromQuery(
                        buildQuery(params)
                            .where { buildQueryParams(params) and (Tables.Actions.id less after!!) }
                            .orderBy(Tables.Actions.id, SortOrder.DESC)
                            .limit(take)
                    )
                }
            }
            first = false
            if (chunk.isEmpty()) return
            consumer(chunk)
            lastId = chunk.last().id
            remaining -= chunk.size
            if (chunk.size < take) return
        }
    }

    suspend fun countActions(params: ActionSearchParams): Long = read {
        countActions(params)
    }

    suspend fun rollbackActions(params: ActionSearchParams): List<ActionType> = execute {
        val actions = getActionsFromQuery(selection(params, Preview.Type.ROLLBACK))
        rollbackActions(actions.mapTo(HashSet()) { it.id })
        return@execute actions
    }

    suspend fun rollbackActions(actionIds: Set<Int>) = execute {
        return@execute rollbackActions(actionIds)
    }

    suspend fun restoreActions(params: ActionSearchParams): List<ActionType> = execute {
        val actions = getActionsFromQuery(selection(params, Preview.Type.RESTORE))
        restoreActions(actions.mapTo(HashSet()) { it.id })
        return@execute actions
    }

    suspend fun restoreActions(actionIds: Set<Int>) = execute {
        return@execute restoreActions(actionIds)
    }

    class Selection(val actions: List<ActionType>?, val total: Long)

    suspend fun selectActions(params: ActionSearchParams, type: Preview.Type, limit: Int): Selection = read {
        val rolledBack = type == Preview.Type.RESTORE
        if (limit > 0) {
            val total = Tables.Actions.selectAll()
                .where { buildQueryParams(params) and (Tables.Actions.rolledBack eq rolledBack) }
                .count()
            if (total > limit) return@read Selection(null, total)
        }
        val actions = getActionsFromQuery(selection(params, type).fetchSize(FETCH_SIZE), limit)
        if (limit > 0 && actions.size > limit) Selection(null, actions.size.toLong()) else Selection(actions, actions.size.toLong())
    }

    private fun Transaction.selection(params: ActionSearchParams, type: Preview.Type): Query {
        val rolledBack = type == Preview.Type.RESTORE
        return buildQuery(params)
            .where(buildQueryParams(params) and (Tables.Actions.rolledBack eq rolledBack))
            .orderBy(Tables.Actions.id, if (rolledBack) SortOrder.ASC else SortOrder.DESC)
    }

    private val identifiers = ConcurrentHashMap<String, ResourceLocation>()
    private val worldKeys = ConcurrentHashMap<String, Optional<ResourceLocation>>()

    private fun identifier(text: String): ResourceLocation {
        identifiers[text]?.let { return it }
        val parsed = ResourceLocation.parse(text)
        if (identifiers.size < MAX_CACHED_IDENTIFIERS) identifiers[text] = parsed
        return parsed
    }

    private fun worldKey(text: String): ResourceLocation? {
        worldKeys[text]?.let { return it.orElse(null) }
        val parsed = Optional.ofNullable(ResourceLocation.tryParse(text))
        if (worldKeys.size < MAX_CACHED_IDENTIFIERS) worldKeys[text] = parsed
        return parsed.orElse(null)
    }

    private fun getActionsFromQuery(query: Query, limit: Int = 0): List<ActionType> {
        val actions = mutableListOf<ActionType>()
        val strings = HashMap<String, String>()
        val profiles = HashMap<UUID, GameProfile>()
        val oldObjects = Tables.ObjectIdentifiers.alias("oldObjects")[Tables.ObjectIdentifiers.identifier]

        fun shared(text: String?): String? = text?.let { strings.getOrPut(it) { it } }

        for (action in query) {
            val typeSupplier = ActionRegistry.getType(action[Tables.ActionIdentifiers.actionIdentifier])
            if (typeSupplier == null) {
                logWarn("Unknown action type ${action[Tables.ActionIdentifiers.actionIdentifier]}")
                continue
            }

            val type = typeSupplier.get()
            type.id = action[Tables.Actions.id].value
            type.timestamp = action[Tables.Actions.timestamp]
            type.pos = BlockPos(action[Tables.Actions.x], action[Tables.Actions.y], action[Tables.Actions.z])
            type.world = worldKey(action[Tables.Worlds.identifier])
            type.objectIdentifier = identifier(action[Tables.ObjectIdentifiers.identifier])
            type.oldObjectIdentifier = identifier(action[oldObjects])
            type.objectState = shared(action[Tables.Actions.blockState])
            type.oldObjectState = shared(action[Tables.Actions.oldBlockState])
            type.sourceName = shared(action[Tables.Sources.name])!!
            type.sourceProfile = action.getOrNull(Tables.Players.playerId)?.let { uuid ->
                profiles.getOrPut(uuid) { GameProfile(uuid, action[Tables.Players.playerName]) }
            }
            type.extraData = action[Tables.Actions.extraData]
            type.rolledBack = action[Tables.Actions.rolledBack]

            actions.add(type)
            if (limit > 0 && actions.size > limit) break
        }

        return actions
    }

    private fun buildQueryParams(params: ActionSearchParams): Op<Boolean> {
        var op: Op<Boolean> = Op.TRUE

        if (params.bounds != null) {
            op = op.and(axis(Tables.Actions.x, params.bounds.minX(), params.bounds.maxX()))
            op = op.and(axis(Tables.Actions.y, params.bounds.minY(), params.bounds.maxY()))
            op = op.and(axis(Tables.Actions.z, params.bounds.minZ(), params.bounds.maxZ()))
        }

        if (params.before != null && params.after != null) {
            op = op.and {
                Tables.Actions.timestamp.greaterEq(params.after) and Tables.Actions.timestamp.lessEq(params.before)
            }
        } else if (params.before != null) {
            op = op.and { Tables.Actions.timestamp.lessEq(params.before) }
        } else if (params.after != null) {
            op = op.and { Tables.Actions.timestamp.greaterEq(params.after) }
        }

        if (params.rolledBack != null) {
            op = op.and { Tables.Actions.rolledBack.eq(params.rolledBack) }
        }

        val avoidIndexes = isH2 && params.bounds != null

        op = if (avoidIndexes) {
            addUnindexedParameters(op, params.sourceNames, ::getSourceId, Tables.Actions.sourceName)
        } else {
            addParameters(
                op,
                params.sourceNames,
                DatabaseManager::getSourceId,
                Tables.Actions.sourceName
            )
        }

        op = if (avoidIndexes) {
            addUnindexedParameters(op, params.actions, ::getActionId, Tables.Actions.actionIdentifier)
        } else {
            addParameters(
                op,
                params.actions,
                DatabaseManager::getActionId,
                Tables.Actions.actionIdentifier
            )
        }

        op = if (isH2) {
            addUnindexedParameters(op, params.worlds, ::getWorldId, Tables.Actions.world)
        } else {
            addParameters(
                op,
                params.worlds,
                DatabaseManager::getWorldId,
                Tables.Actions.world
            )
        }

        op = if (avoidIndexes) {
            addUnindexedParameters(
                op,
                params.objects,
                ::getRegistryKeyId,
                Tables.Actions.objectId,
                Tables.Actions.oldObjectId
            )
        } else if (isH2 && params.after == null && params.before == null) {
            addObjectParameters(op, params.objects)
        } else {
            addParameters(
                op,
                params.objects,
                DatabaseManager::getRegistryKeyId,
                Tables.Actions.objectId,
                Tables.Actions.oldObjectId
            )
        }

        op = if (avoidIndexes) {
            addUnindexedParameters(op, params.sourcePlayerIds, ::getPlayerId, Tables.Actions.sourcePlayer)
        } else {
            addParameters(
                op,
                params.sourcePlayerIds,
                DatabaseManager::getPlayerId,
                Tables.Actions.sourcePlayer
            )
        }

        params.claimChunks?.let { op = op.and(claimFilter(it)) }

        return op
    }

    private fun axis(column: Column<Int>, min: Int, max: Int): Op<Boolean> = when {
        min == max -> Op.build { column eq min }
        isH2 -> Between(column, intLiteral(min), intLiteral(max))
        else -> Op.build { column.between(min, max) }
    }

    private class Unindexed(
        private val column: Column<*>,
        private val ids: Collection<Int>,
        private val allowed: Boolean
    ) : Op<Boolean>() {
        override fun toQueryBuilder(queryBuilder: QueryBuilder) = queryBuilder {
            append("((")
            append(column)
            append(if (allowed) " + 0) IN (" else " + 0) NOT IN (")
            append(ids.joinToString(", "))
            append(")")
            if (!allowed && column.columnType.nullable) {
                append(" OR ")
                append(column)
                append(" IS NULL")
            }
            append(")")
        }
    }

    private fun <T> addUnindexedParameters(
        op: Op<Boolean>,
        paramSet: Collection<Negatable<T>>?,
        objectToId: (T) -> Int?,
        vararg columns: Column<*>
    ): Op<Boolean> {
        if (paramSet.isNullOrEmpty()) return op
        val allowed = mutableListOf<Int>()
        val denied = mutableListOf<Int>()
        for (entry in paramSet) {
            val id = objectToId(entry.property) ?: return Op.FALSE
            if (entry.allowed) allowed.add(id) else denied.add(id)
        }
        var result = op
        if (allowed.isNotEmpty()) {
            val matches = columns.map { Unindexed(it, allowed, true) }
            result = result.and(if (matches.size == 1) matches[0] else OrOp(matches))
        }
        if (denied.isNotEmpty()) {
            val excluded = columns.map { Unindexed(it, denied, false) }
            result = result.and(if (excluded.size == 1) excluded[0] else AndOp(excluded))
        }
        return result
    }

    private fun addObjectParameters(op: Op<Boolean>, objects: Collection<Negatable<ResourceLocation>>?): Op<Boolean> {
        if (objects.isNullOrEmpty()) return op
        val allowed = mutableListOf<EntityID<Int>>()
        val denied = mutableListOf<Negatable<Int>>()
        for (entry in objects) {
            val id = getRegistryKeyId(entry.property) ?: return Op.FALSE
            if (entry.allowed) {
                allowed.add(EntityID(id, Tables.ObjectIdentifiers))
            } else {
                denied.add(Negatable(id, false))
            }
        }
        var result = op
        if (allowed.isNotEmpty()) {
            val matching = Union(
                Tables.Actions.select(Tables.Actions.id).where { Tables.Actions.objectId inList allowed },
                Tables.Actions.select(Tables.Actions.id).where { Tables.Actions.oldObjectId inList allowed }
            )
            result = result.and(Tables.Actions.id inSubQuery matching)
        }
        return addParameters(result, denied, Tables.Actions.objectId, Tables.Actions.oldObjectId)
    }

    private fun claimFilter(chunks: Map<ResourceLocation, Set<ChunkPos>>): Op<Boolean> {
        val worlds = mutableListOf<Op<Boolean>>()
        for ((world, claimed) in chunks) {
            val worldId = getWorldId(world) ?: continue
            val areas = claimRectangles(claimed).map { (x1, z1, x2, z2) ->
                Op.build {
                    (Tables.Actions.x greaterEq intLiteral(x1 shl 4)) and
                        (Tables.Actions.x lessEq intLiteral((x2 shl 4) + 15)) and
                        (Tables.Actions.z greaterEq intLiteral(z1 shl 4)) and
                        (Tables.Actions.z lessEq intLiteral((z2 shl 4) + 15))
                }
            }
            if (areas.isEmpty()) continue
            val inWorld = if (isH2) Unindexed(Tables.Actions.world, listOf(worldId), true) else Op.build { Tables.Actions.world eq worldId }
            worlds.add(inWorld and balancedOr(areas))
        }
        return if (worlds.isEmpty()) Op.FALSE else balancedOr(worlds)
    }

    private fun claimRectangles(claimed: Set<ChunkPos>): List<IntArray> {
        val done = mutableListOf<IntArray>()
        val open = HashMap<Pair<Int, Int>, IntArray>()
        for ((z, row) in claimed.groupBy { it.z }.toSortedMap()) {
            val xs = row.map { it.x }.sorted()
            val segments = mutableListOf<Pair<Int, Int>>()
            var start = xs.first()
            var end = start
            for (x in xs.drop(1)) {
                if (x == end + 1) {
                    end = x
                } else {
                    segments.add(start to end)
                    start = x
                    end = x
                }
            }
            segments.add(start to end)
            val next = HashMap<Pair<Int, Int>, IntArray>()
            for (segment in segments) {
                val rect = open.remove(segment)
                if (rect != null && rect[3] == z - 1) {
                    rect[3] = z
                    next[segment] = rect
                } else {
                    rect?.let { done.add(it) }
                    next[segment] = intArrayOf(segment.first, z, segment.second, z)
                }
            }
            done.addAll(open.values)
            open.clear()
            open.putAll(next)
        }
        done.addAll(open.values)
        return done
    }

    private fun balancedOr(ops: List<Op<Boolean>>): Op<Boolean> = when {
        ops.size == 1 -> ops[0]
        ops.size <= OR_GROUP_SIZE -> OrOp(ops)
        else -> {
            val groupSize = (ops.size + OR_GROUP_SIZE - 1) / OR_GROUP_SIZE
            OrOp(ops.chunked(groupSize).map { balancedOr(it) })
        }
    }

    private fun <E : Comparable<E>, C : EntityID<E>?, T> addParameters(
        op: Op<Boolean>,
        paramSet: Collection<Negatable<T>>?,
        objectToId: Function<T, E?>,
        column: Column<C>,
        orColumn: Column<C>? = null,
    ): Op<Boolean> {
        val idParamSet = mutableSetOf<Negatable<E>>()
        paramSet?.forEach {
            val paramId = objectToId.apply(it.property)
            if (paramId != null) {
                idParamSet.add(Negatable(paramId, it.allowed))
            } else {
                return Op.FALSE
            }
        }
        return addParameters(op, idParamSet, column, orColumn)
    }

    private fun <E : Comparable<E>, C : EntityID<E>?> addParameters(
        op: Op<Boolean>,
        paramSet: Collection<Negatable<E>>?,
        column: Column<C>,
        orColumn: Column<C>? = null,
    ): Op<Boolean> {
        fun addAllowedParameters(
            allowed: Collection<E>,
            op: Op<Boolean>
        ): Op<Boolean> {
            if (allowed.isEmpty()) return op

            var operator = if (orColumn != null) {
                Op.build { column eq allowed.first() or (orColumn eq allowed.first()) }
            } else {
                Op.build { column eq allowed.first() }
            }

            allowed.stream().skip(1).forEach { param ->
                operator = if (orColumn != null) {
                    operator.or { column eq param or (orColumn eq param) }
                } else {
                    operator.or { column eq param }
                }
            }

            return op.and { operator }
        }

        fun addDeniedParameters(
            denied: Collection<E>,
            op: Op<Boolean>
        ): Op<Boolean> {
            if (denied.isEmpty()) return op

            var operator = if (orColumn != null) {
                Op.build { column neq denied.first() and (orColumn neq denied.first()) }
            } else {
                Op.build { column neq denied.first() or column.isNull() }
            }

            denied.stream().skip(1).forEach { param ->
                operator = if (orColumn != null) {
                    operator.and { column neq param and (orColumn neq param) }
                } else {
                    operator.and { column neq param or column.isNull() }
                }
            }

            return op.and { operator }
        }

        if (paramSet.isNullOrEmpty()) return op

        var newOp = op
        newOp = addAllowedParameters(paramSet.filter { it.allowed }.map { it.property }, newOp)
        newOp = addDeniedParameters(paramSet.filterNot { it.allowed }.map { it.property }, newOp)

        return newOp
    }

    suspend fun logActionBatch(actions: List<ActionType>, retry: Boolean = true) {
        execute(if (retry) MAX_QUERY_RETRIES else 1) {
            insertActions(actions)
        }
    }

    suspend fun isReachable(): Boolean = try {
        execute(1) {
            exec("SELECT 1") { }
        }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    suspend fun registerWorld(identifier: ResourceLocation) =
        execute {
            insertWorld(identifier)
        }

    suspend fun registerActionType(id: String) =
        execute {
            insertActionType(id)
        }

    suspend fun logPlayer(uuid: UUID, name: String) =
        execute {
            PlayerNames.remember(uuid, name)
            insertOrUpdatePlayer(uuid, name)
        }

    suspend fun insertIdentifiers(identifiers: Collection<ResourceLocation>) =
        execute {
            insertRegKeys(identifiers)
        }

    private suspend fun <T : Any?> execute(body: suspend Transaction.() -> T): T = execute(MAX_QUERY_RETRIES, body)

    private suspend fun <T : Any?> execute(attempts: Int, body: suspend Transaction.() -> T): T {
        while (Ledger.server.overworld()?.noSave != false) {
            delay(timeMillis = 1000)
        }

        return newSuspendedTransaction(context = databaseContext, db = database) {
            repetitionAttempts = attempts
            minRepetitionDelay = MIN_RETRY_DELAY
            maxRepetitionDelay = MAX_RETRY_DELAY
            logSql()
            body(this)
        }
    }

    private suspend fun <T : Any?> read(
        timeoutSeconds: Int = Ledger.config[SearchSpec.queryTimeoutSeconds],
        body: Transaction.() -> T
    ): T {
        val job = currentCoroutineContext()[Job]
        return newSuspendedTransaction(context = readContext, db = readDatabase) {
            repetitionAttempts = 1
            if (timeoutSeconds > 0) queryTimeout = timeoutSeconds
            logSql()
            QueryGuard.guard(this, job, timeoutSeconds) { body(this) }
        }
    }

    private fun Transaction.logSql() {
        if (Ledger.config[DatabaseSpec.logSQL]) {
            addLogger(object : SqlLogger {
                override fun log(context: StatementContext, transaction: Transaction) {
                    Ledger.logger.info("SQL: ${context.expandArgs(transaction)}")
                }
            })
        }
    }

    suspend fun purgeActions(params: ActionSearchParams): Long {
        searchStates.clear()
        return deleteInChunks { buildQueryParams(params) }
    }

    suspend fun searchPlayers(players: Set<GameProfile>): List<PlayerResult> =
        read {
            selectPlayers(players)
        }

    private fun Transaction.insertActionType(id: String) {
        Tables.ActionIdentifiers.insertIgnore {
            it[actionIdentifier] = id
        }
    }

    private fun Transaction.insertWorld(identifier: ResourceLocation) {
        Tables.Worlds.insertIgnore {
            it[this.identifier] = identifier.toString()
        }
    }

    private fun Transaction.insertRegKeys(identifiers: Collection<ResourceLocation>) {
        Tables.ObjectIdentifiers.batchInsert(identifiers, true) { identifier ->
            this[Tables.ObjectIdentifiers.identifier] = identifier.toString()
        }
    }

    private fun Transaction.insertActions(actions: List<ActionType>) {
        Tables.Actions.batchInsert(actions, shouldReturnGeneratedValues = false) { action ->
            this[Tables.Actions.actionIdentifier] = getOrCreateActionId(action.identifier)
            this[Tables.Actions.timestamp] = action.timestamp
            this[Tables.Actions.x] = action.pos.x
            this[Tables.Actions.y] = action.pos.y
            this[Tables.Actions.z] = action.pos.z
            this[Tables.Actions.objectId] = getOrCreateRegistryKeyId(action.objectIdentifier)
            this[Tables.Actions.oldObjectId] = getOrCreateRegistryKeyId(action.oldObjectIdentifier)
            this[Tables.Actions.world] = getOrCreateWorldId(action.world ?: Ledger.server.overworld().dimension().location())
            this[Tables.Actions.blockState] = action.objectState
            this[Tables.Actions.oldBlockState] = action.oldObjectState
            this[Tables.Actions.sourceName] = getOrCreateSourceId(action.sourceName)
            this[Tables.Actions.sourcePlayer] = action.sourceProfile?.let { getOrCreatePlayerId(it) }
            this[Tables.Actions.extraData] = action.extraData
        }
    }

    private fun Transaction.insertOrUpdatePlayer(uuid: UUID, name: String) {
        val player = Tables.Player.find { Tables.Players.playerId eq uuid }.firstOrNull()

        if (player != null) {
            player.lastJoin = Instant.now()
            player.playerName = name
        } else {
            Tables.Player.new {
                this.playerId = uuid
                this.playerName = name
            }
        }
    }

    private class SearchState(val total: Long, val createdAt: Long) {
        val pageEnds = ConcurrentHashMap<Int, Int>()
    }

    private val searchStates = ConcurrentHashMap<Pair<ActionSearchParams, Any?>, SearchState>()

    private fun searchKey(params: ActionSearchParams) = params to params.claimChunks

    private fun Transaction.searchState(params: ActionSearchParams, fresh: Boolean): SearchState {
        val key = searchKey(params)
        val now = System.currentTimeMillis()
        if (!fresh) {
            searchStates[key]?.takeIf { now - it.createdAt < SEARCH_STATE_MILLIS }?.let { return it }
        }
        if (searchStates.size >= MAX_SEARCH_STATES) {
            searchStates.entries.removeIf { now - it.value.createdAt >= SEARCH_STATE_MILLIS }
            if (searchStates.size >= MAX_SEARCH_STATES) searchStates.clear()
        }
        return SearchState(countActions(params), now).also { searchStates[key] = it }
    }

    private fun Transaction.selectActionsSearch(params: ActionSearchParams, page: Int): SearchResults {
        val state = searchState(params, page <= 1)
        if (state.total == 0L) return SearchResults(mutableListOf(), params, page, 0)

        val pageSize = config[SearchSpec.pageSize]
        val actions = selectRows(params, pageSize, page)
        val totalPages = ceil(state.total.toDouble() / pageSize.toDouble()).toInt()

        return SearchResults(actions, params, page, totalPages)
    }

    private fun Transaction.selectPage(params: ActionSearchParams, page: Int, pages: Int): List<ActionType> =
        selectRows(params, config[SearchSpec.pageSize] * pages, page)

    private fun Transaction.selectRows(params: ActionSearchParams, rows: Int, page: Int): List<ActionType> {
        val pageSize = config[SearchSpec.pageSize]
        val state = searchStates[searchKey(params)]
        val before = if (page > 1) state?.pageEnds?.get(page - 1) else null
        val query = if (before != null) {
            buildQuery(params)
                .where { buildQueryParams(params) and (Tables.Actions.id less before) }
                .orderBy(Tables.Actions.id, SortOrder.DESC)
                .limit(rows)
        } else {
            buildQuery(params)
                .where { buildQueryParams(params) }
                .orderBy(Tables.Actions.id, SortOrder.DESC)
                .limit(rows, pageSize.toLong() * (page - 1))
        }
        val actions = getActionsFromQuery(query)
        if (state != null && actions.size >= pageSize) {
            for (index in pageSize - 1 until actions.size step pageSize) {
                state.pageEnds[page + index / pageSize] = actions[index].id
            }
        }
        return actions
    }

    private fun Transaction.countActions(params: ActionSearchParams): Long = Tables.Actions
        .selectAll()
        .andWhere { buildQueryParams(params) }
        .count()

    private fun Transaction.buildQuery(params: ActionSearchParams): Query {
        val actionsFirst = params.bounds != null || params.after != null || params.before != null
        val lookup = if (isH2 && actionsFirst) JoinType.LEFT else JoinType.INNER
        return Tables.Actions
            .join(Tables.ActionIdentifiers, lookup, Tables.Actions.actionIdentifier, Tables.ActionIdentifiers.id)
            .join(Tables.Worlds, lookup, Tables.Actions.world, Tables.Worlds.id)
            .leftJoin(Tables.Players)
            .join(
                Tables.oldObjectTable,
                lookup,
                Tables.Actions.oldObjectId,
                Tables.oldObjectTable[Tables.ObjectIdentifiers.id]
            )
            .join(Tables.ObjectIdentifiers, lookup, Tables.Actions.objectId, Tables.ObjectIdentifiers.id)
            .join(Tables.Sources, lookup, Tables.Actions.sourceName, Tables.Sources.id)
            .selectAll()
    }

    private fun Transaction.rollbackActions(actionIds: Set<Int>) = setRolledBack(actionIds, true)

    private fun Transaction.restoreActions(actionIds: Set<Int>) = setRolledBack(actionIds, false)

    private fun Transaction.setRolledBack(actionIds: Set<Int>, value: Boolean) {
        for (chunk in actionIds.chunked(MAX_IDS_PER_STATEMENT)) {
            Tables.Actions
                .update({ Tables.Actions.id inList chunk }) {
                    it[rolledBack] = value
                }
        }
    }

    suspend fun filterByRolledBack(actionIds: Collection<Int>, rolledBack: Boolean): Set<Int> = execute {
        val found = HashSet<Int>()
        for (chunk in actionIds.chunked(MAX_IDS_PER_STATEMENT)) {
            Tables.Actions
                .select(Tables.Actions.id)
                .where { (Tables.Actions.id inList chunk) and (Tables.Actions.rolledBack eq rolledBack) }
                .forEach { found.add(it[Tables.Actions.id].value) }
        }
        found
    }

    fun getKnownSources() =
        cache.sourceKeys.asMap().keys

    private fun <T> getObjectId(
        obj: T,
        cache: Cache<T, Int>,
        table: EntityClass<Int, Entity<Int>>,
        column: Column<T>
    ): Int? = getObjectId(obj, Function.identity(), cache, table, column)

    private fun <T, S> getObjectId(
        obj: T,
        mapper: Function<T, S>,
        cache: Cache<T, Int>,
        table: EntityClass<Int, Entity<Int>>,
        column: Column<S>
    ): Int? {
        cache.getIfPresent(obj)?.let { return it }
        return table.find { column eq mapper.apply(obj) }.firstOrNull()?.id?.value?.also {
            cache.put(obj, it)
        }
    }

    private fun <T> getOrCreateObjectId(
        obj: T,
        cache: Cache<T, Int>,
        entity: IntEntityClass<*>,
        table: IntIdTable,
        column: Column<T>
    ): Int =
        getOrCreateObjectId(obj, Function.identity(), cache, entity, table, column)

    private fun <T, S> getOrCreateObjectId(
        obj: T,
        mapper: Function<T, S>,
        cache: Cache<T, Int>,
        entity: IntEntityClass<*>,
        table: IntIdTable,
        column: Column<S>
    ): Int {
        getObjectId(obj, mapper, cache, entity, column)?.let { return it }

        return entity[
            table.insertAndGetId {
                it[column] = mapper.apply(obj)
            }
        ].id.value.also { cache.put(obj, it) }
    }

    private fun getOrCreatePlayerId(profile: GameProfile): Int {
        getPlayerId(profile.id)?.let { return it }
        val name = (profile.name?.takeIf { it.isNotBlank() } ?: profile.id.toString()).take(MAX_PLAYER_NAME_LENGTH)
        return Tables.Players.insertAndGetId {
            it[Tables.Players.playerId] = profile.id
            it[Tables.Players.playerName] = name
        }.value.also { cache.playerKeys.put(profile.id, it) }
    }

    private fun sourceKey(source: String) = source.take(MAX_SOURCE_NAME_LENGTH)

    private fun getOrCreateSourceId(source: String): Int =
        getOrCreateObjectId(sourceKey(source), cache.sourceKeys, Tables.Source, Tables.Sources, Tables.Sources.name)

    private fun getOrCreateActionId(actionTypeId: String): Int =
        getOrCreateObjectId(
            actionTypeId,
            cache.actionIdentifierKeys,
            Tables.ActionIdentifier,
            Tables.ActionIdentifiers,
            Tables.ActionIdentifiers.actionIdentifier
        )

    private fun getOrCreateRegistryKeyId(identifier: ResourceLocation): Int =
        getOrCreateObjectId(
            identifier,
            ResourceLocation::toString,
            cache.objectIdentifierKeys,
            Tables.ObjectIdentifier,
            Tables.ObjectIdentifiers,
            Tables.ObjectIdentifiers.identifier
        )

    private fun getOrCreateWorldId(identifier: ResourceLocation): Int =
        getOrCreateObjectId(
            identifier,
            ResourceLocation::toString,
            cache.worldIdentifierKeys,
            Tables.World,
            Tables.Worlds,
            Tables.Worlds.identifier
        )

    private fun getPlayerId(playerId: UUID): Int? =
        getObjectId(playerId, cache.playerKeys, Tables.Player, Tables.Players.playerId)

    private fun getSourceId(source: String): Int? =
        getObjectId(sourceKey(source), cache.sourceKeys, Tables.Source, Tables.Sources.name)

    private fun getActionId(actionTypeId: String): Int? =
        getObjectId(
            actionTypeId,
            cache.actionIdentifierKeys,
            Tables.ActionIdentifier,
            Tables.ActionIdentifiers.actionIdentifier
        )

    private fun getRegistryKeyId(identifier: ResourceLocation): Int? =
        getObjectId(
            identifier,
            ResourceLocation::toString,
            cache.objectIdentifierKeys,
            Tables.ObjectIdentifier,
            Tables.ObjectIdentifiers.identifier
        )

    private fun getWorldId(identifier: ResourceLocation): Int? =
        getObjectId(
            identifier,
            ResourceLocation::toString,
            cache.worldIdentifierKeys,
            Tables.World,
            Tables.Worlds.identifier
        )

    private suspend fun deleteInChunks(condition: () -> Op<Boolean>): Long {
        var deleted = 0L
        while (true) {
            val removed = execute {
                val ids = Tables.Actions.select(Tables.Actions.id)
                    .where { condition() }
                    .limit(PURGE_CHUNK_ROWS)
                    .map { it[Tables.Actions.id].value }
                for (chunk in ids.chunked(MAX_IDS_PER_STATEMENT)) {
                    Tables.Actions.deleteWhere { Tables.Actions.id inList chunk }
                }
                ids.size
            }
            deleted += removed
            if (removed < PURGE_CHUNK_ROWS) return deleted
        }
    }

    private fun Transaction.selectPlayers(players: Set<GameProfile>): List<PlayerResult> {
        val query = Tables.Players.selectAll()
        for (player in players) {
            query.orWhere { Tables.Players.playerId eq player.id }
        }

        return Tables.Player.wrapRows(query).toList().map { PlayerResult.fromRow(it) }
    }
}
