package com.github.quiltservertools.ledger.callbacks

/**
 * Ledger's callback events. On Fabric these were Fabric API events; this keeps the same shape
 * (`EVENT.register(...)`, `EVENT.invoker()`) so callers don't change.
 *
 * Listeners run in the order they were registered.
 */
class Event<T : Any> internal constructor(
    private val type: Class<in T>,
    private val invokerFactory: (Array<T>) -> T
) {
    @Volatile
    private var listeners: Array<T> = newArray(0)

    @Volatile
    private var invoker: T = invokerFactory(listeners)

    fun register(listener: T) {
        synchronized(this) {
            val next = newArray(listeners.size + 1)
            System.arraycopy(listeners, 0, next, 0, listeners.size)
            next[listeners.size] = listener
            listeners = next
            invoker = invokerFactory(next)
        }
    }

    fun invoker(): T = invoker

    @Suppress("UNCHECKED_CAST")
    private fun newArray(size: Int): Array<T> = java.lang.reflect.Array.newInstance(type, size) as Array<T>
}

object EventFactory {
    @JvmStatic
    fun <T : Any> createArrayBacked(type: Class<in T>, invokerFactory: (Array<T>) -> T): Event<T> =
        Event(type, invokerFactory)
}
