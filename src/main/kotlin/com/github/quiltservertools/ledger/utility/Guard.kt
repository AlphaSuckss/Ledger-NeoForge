package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.Ledger
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Supplier

object Guard {
    private const val REPEAT_MILLIS = 60_000L
    private const val STACK_LINES = 8
    private val reports = ConcurrentHashMap<String, Report>()

    private class Report(var lastLogged: Long, var skipped: Int)

    @JvmStatic
    fun report(where: String, error: Throwable) {
        if (error is VirtualMachineError && error !is StackOverflowError) throw error
        val now = System.currentTimeMillis()
        val report = reports.computeIfAbsent(where) { Report(0L, 0) }
        val skipped: Int
        synchronized(report) {
            if (report.lastLogged != 0L && now - report.lastLogged < REPEAT_MILLIS) {
                report.skipped++
                return
            }
            skipped = report.skipped
            report.lastLogged = now
            report.skipped = 0
        }
        val repeats = if (skipped > 0) " ($skipped more times since the last warning)" else ""
        val message = "Ledger hit an error in $where and skipped it, the game was not affected$repeats"
        if (error is StackOverflowError) {
            Ledger.logger.warn("$message: StackOverflowError at ${error.stackTrace.take(STACK_LINES).joinToString(" <- ")}")
        } else {
            Ledger.logger.warn(message, error)
        }
    }

    @JvmStatic
    fun run(where: String, block: Runnable) {
        try {
            block.run()
        } catch (e: Throwable) {
            report(where, e)
        }
    }

    @JvmStatic
    fun <T> call(where: String, fallback: T, block: Supplier<T>): T = try {
        block.get()
    } catch (e: Throwable) {
        report(where, e)
        fallback
    }

}

inline fun guard(where: String, block: () -> Unit) {
    try {
        block()
    } catch (e: Throwable) {
        Guard.report(where, e)
    }
}
