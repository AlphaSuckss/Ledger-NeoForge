package com.github.quiltservertools.ledger.actionutils

import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.logWarn
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.MinecraftServer
import kotlin.math.min

class RollbackTask(
    val owner: String,
    val source: CommandSourceStack,
    val type: Preview.Type,
    private val actions: List<ActionType>,
    val undo: Boolean,
    val onFinish: ((Boolean) -> Unit)? = null
) {
    val applied = ArrayList<ActionType>()
    val fails = LinkedHashMap<String, Int>()
    var failed = 0
        private set
    var position = 0
        private set
    var ticks = 0
        private set
    var cancelled = false
        private set

    private val unsaved = HashSet<Int>()

    val total get() = actions.size
    val remaining get() = actions.size - position
    val done get() = cancelled || position >= actions.size

    fun step(server: MinecraftServer, limit: Int, deadline: Long = 0L) {
        ticks++
        val end = min(actions.size, position + limit)
        var steps = 0
        while (position < end) {
            if (deadline != 0L && steps++ > 0 && System.nanoTime() - deadline > 0) return
            val action = actions[position++]
            if (apply(action, server)) {
                applied.add(action)
                unsaved.add(action.id)
            } else {
                failed++
                fails[action.identifier] = (fails[action.identifier] ?: 0) + 1
            }
        }
    }

    private fun apply(action: ActionType, server: MinecraftServer): Boolean = try {
        when (type) {
            Preview.Type.ROLLBACK -> action.rollback(server)
            Preview.Type.RESTORE -> action.restore(server)
        }
    } catch (e: Exception) {
        logWarn("Failed to apply ${action.identifier} #${action.id} at ${action.pos}", e)
        false
    }

    fun actionIds(): Set<Int> = actions.mapTo(HashSet()) { it.id }

    fun cancel() {
        cancelled = true
    }

    fun takeUnsaved(): Set<Int> {
        val ids = HashSet(unsaved)
        unsaved.clear()
        return ids
    }
}
