package com.github.quiltservertools.ledger.database

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.compat.FakePlayerCompat
import com.github.quiltservertools.ledger.config.LedgerSettings
import com.github.quiltservertools.ledger.logWarn
import com.github.quiltservertools.ledger.utility.DebugLogger
import com.github.quiltservertools.ledger.utility.Guard
import com.github.quiltservertools.ledger.utility.PlacementBuffer
import com.github.quiltservertools.ledger.utility.ticks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.LinkedBlockingDeque
import kotlin.time.Duration.Companion.seconds

object ActionQueueService {
    private class Unwritten(val remaining: List<ActionType>, cause: Throwable?) : Exception(cause)

    private const val OFFLINE_RETRY_SECONDS = 10
    private const val BACKLOG_FACTOR = 4
    private const val MAX_BATCH_FACTOR = 10
    private const val WARNING_INTERVAL_MILLIS = 60_000L
    private const val DRAIN_RETRY_SECONDS = 5
    private const val MAX_DEPTH = 8
    private val depth = ThreadLocal.withInitial { IntArray(1) }
    private val queue = LinkedBlockingDeque<ActionType>()
    private lateinit var job: Job
    private var lastWarning = 0L
    private var writtenSinceWarning = 0L

    val size: Int get() = queue.size

    fun start() {
        job = Ledger.launch {
            while (isActive) {
                if (queue.size < LedgerSettings.batchSize) {
                    delay(LedgerSettings.batchDelay.ticks)
                }
                if (queue.isEmpty()) continue
                try {
                    drainBatch(false)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logWarn("Could not write ${queue.size} queued actions to the database, retrying", e)
                    delay(OFFLINE_RETRY_SECONDS.seconds)
                }
            }
        }
    }

    fun addToQueue(action: ActionType): Boolean {
        val depth = this.depth.get()
        if (depth[0] >= MAX_DEPTH) {
            Guard.report("the action queue", IllegalStateException("Actions kept queueing each other, dropped ${action.identifier}"))
            return false
        }
        depth[0]++
        return try {
            if (PlacementBuffer.hold(action)) return true
            if (action.isBlacklisted()) return false
            if (FakePlayerCompat.intercept(action)) return true
            enqueue(action)
        } catch (e: Throwable) {
            Guard.report("the action queue", e)
            false
        } finally {
            depth[0]--
        }
    }

    fun addResolved(action: ActionType): Boolean = try {
        if (action.isBlacklisted()) false else enqueue(action)
    } catch (e: Throwable) {
        Guard.report("the action queue", e)
        false
    }

    private fun enqueue(action: ActionType): Boolean {
        DebugLogger.log(action)
        return queue.add(action)
    }

    suspend fun drainAll() {
        if (!::job.isInitialized) return
        job.cancel()
        while (queue.isNotEmpty()) {
            try {
                drainBatch(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logWarn("Could not write ${queue.size} queued actions to the database, retrying", e)
                delay(DRAIN_RETRY_SECONDS.seconds)
            }
        }
    }

    private fun batchLimit(draining: Boolean): Int {
        val base = LedgerSettings.batchSize
        val backlog = queue.size
        return if (draining || backlog > base * BACKLOG_FACTOR) {
            minOf(backlog, base * MAX_BATCH_FACTOR).coerceAtLeast(base)
        } else {
            base
        }
    }

    private suspend fun drainBatch(draining: Boolean) {
        val batch = ArrayList<ActionType>(minOf(queue.size, batchLimit(draining)))
        queue.drainTo(batch, batchLimit(draining))
        try {
            write(batch, true)
        } catch (e: Unwritten) {
            e.remaining.asReversed().forEach { queue.addFirst(it) }
            throw e.cause ?: e
        }
        warnIfBehind(batch.size)
    }

    private fun warnIfBehind(written: Int) {
        writtenSinceWarning += written
        val limit = LedgerSettings.queueWarningSize
        val backlog = queue.size
        val now = System.currentTimeMillis()
        if (limit <= 0 || backlog < limit || now - lastWarning < WARNING_INTERVAL_MILLIS) return
        val seconds = if (lastWarning == 0L) 0L else (now - lastWarning) / MILLIS_PER_SECOND
        val rate = if (seconds > 0) " at about ${writtenSinceWarning / seconds} per second" else ""
        logWarn("The database is falling behind: $backlog actions are waiting to be written$rate")
        lastWarning = now
        writtenSinceWarning = 0
    }

    private suspend fun write(batch: List<ActionType>, firstTry: Boolean) {
        if (batch.isEmpty()) return
        try {
            DatabaseManager.logActionBatch(batch, firstTry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!DatabaseManager.isReachable()) throw Unwritten(batch, e)
            if (batch.size == 1) {
                val action = batch.first()
                logWarn("The database refused ${action.identifier} at ${action.pos} by ${action.sourceName}, dropping it", e)
                return
            }
            val half = batch.size / 2
            val second = batch.subList(half, batch.size)
            try {
                write(batch.subList(0, half), false)
            } catch (unwritten: Unwritten) {
                throw Unwritten(unwritten.remaining + second, unwritten.cause)
            }
            write(second, false)
        }
    }

    private const val MILLIS_PER_SECOND = 1000L
}
