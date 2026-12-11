package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.database.ActionQueueService
import net.minecraft.world.level.Level

object PlacementBuffer {
    private const val BLOCK_PREFIX = "block-"

    private class Frame {
        val actions = ArrayList<ActionType>()
        var cancelled = false
    }

    private val frames = ThreadLocal.withInitial { ArrayDeque<Frame>() }

    @JvmStatic
    fun begin(level: Level): Boolean {
        if (level.isClientSide) return false
        frames.get().addLast(Frame())
        return true
    }

    @JvmStatic
    fun cancel() {
        frames.get().lastOrNull()?.cancelled = true
    }

    @JvmStatic
    fun end() {
        val frame = frames.get().removeLastOrNull() ?: return
        for (action in frame.actions) {
            if (frame.cancelled && action.identifier.startsWith(BLOCK_PREFIX)) continue
            ActionQueueService.addToQueue(action)
        }
    }

    fun hold(action: ActionType): Boolean {
        val frame = frames.get().lastOrNull() ?: return false
        frame.actions.add(action)
        return true
    }
}
