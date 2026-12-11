package com.github.quiltservertools.ledger.database

import com.github.quiltservertools.ledger.utility.LedgerThreads
import kotlinx.coroutines.Job
import org.jetbrains.exposed.sql.Transaction
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

class QueryStoppedException(message: String) : CancellationException(message)

object QueryGuard {
    private const val CHECK_MILLIS = 250L
    private const val NANOS_PER_SECOND = 1_000_000_000L

    private class ActiveQuery(val transaction: Transaction, val job: Job?, val deadline: Long) {
        @Volatile
        var stopped: String? = null
    }

    private val active = ConcurrentHashMap.newKeySet<ActiveQuery>()
    private var timer: ScheduledExecutorService? = null

    @Synchronized
    fun start() {
        if (timer != null) return
        timer = Executors.newSingleThreadScheduledExecutor(LedgerThreads.factory("Ledger query watchdog"))
            .also { it.scheduleWithFixedDelay(::check, CHECK_MILLIS, CHECK_MILLIS, TimeUnit.MILLISECONDS) }
    }

    fun <T> guard(transaction: Transaction, job: Job?, timeoutSeconds: Int, body: () -> T): T {
        val deadline = if (timeoutSeconds > 0) System.nanoTime() + timeoutSeconds * NANOS_PER_SECOND else 0L
        val query = ActiveQuery(transaction, job, deadline)
        active.add(query)
        try {
            return body()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            query.stopped?.let { throw QueryStoppedException(it) }
            throw e
        } finally {
            active.remove(query)
        }
    }

    private fun check() {
        val now = System.nanoTime()
        for (query in active) {
            val reason = when {
                query.job?.isCancelled == true -> "cancelled"
                query.deadline != 0L && now - query.deadline > 0 -> "timed out"
                else -> null
            } ?: continue
            query.stopped = reason
            try {
                query.transaction.currentStatement?.cancel()
            } catch (_: Exception) {
            }
        }
    }
}
