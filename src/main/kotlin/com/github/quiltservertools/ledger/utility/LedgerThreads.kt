package com.github.quiltservertools.ledger.utility

import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicInteger

object LedgerThreads {
    private val loader: ClassLoader = LedgerThreads::class.java.classLoader

    fun factory(name: String): ThreadFactory {
        val count = AtomicInteger()
        return ThreadFactory { task ->
            Thread(task, if (count.incrementAndGet() == 1) name else "$name ${count.get()}").apply {
                isDaemon = true
                contextClassLoader = loader
            }
        }
    }

    fun dispatcher(name: String, threads: Int): ExecutorCoroutineDispatcher =
        Executors.newFixedThreadPool(threads, factory(name)).asCoroutineDispatcher()
}
