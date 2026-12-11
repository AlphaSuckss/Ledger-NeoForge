package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.config.SearchSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.Component
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

object QueryJobs {
    private val jobs = ConcurrentHashMap<String, MutableSet<Job>>()

    fun launch(source: CommandSourceStack, block: suspend CoroutineScope.() -> Unit): Job {
        val key = source.textName
        val job = Ledger.launch(start = CoroutineStart.LAZY, block = block)
        jobs.compute(key) { _, set -> (set ?: ConcurrentHashMap.newKeySet()).apply { add(job) } }

        val timeout = Ledger.config[SearchSpec.queryTimeoutSeconds]
        val watchdog = if (timeout > 0) {
            Ledger.launch {
                delay(timeout.seconds)
                if (job.isActive) {
                    job.cancel()
                    source.server.execute {
                        source.sendFailure(Component.translatable("error.ledger.query.timeout", timeout))
                    }
                }
            }
        } else {
            null
        }

        job.invokeOnCompletion {
            watchdog?.cancel()
            jobs.computeIfPresent(key) { _, set ->
                set.remove(job)
                if (set.isEmpty()) null else set
            }
        }
        job.start()
        return job
    }

    fun cancel(source: CommandSourceStack): Int {
        val running = jobs.remove(source.textName) ?: return 0
        val active = running.filter { it.isActive }
        active.forEach { it.cancel() }
        return active.size
    }
}
