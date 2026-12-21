package com.github.quiltservertools.ledger.actionutils

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.actions.ItemChangeActionType
import com.github.quiltservertools.ledger.actions.MobActionType
import com.github.quiltservertools.ledger.actions.PlayerDeathActionType
import com.github.quiltservertools.ledger.compat.create.ContraptionMoveActionType
import com.github.quiltservertools.ledger.config.RollbackSpec
import com.github.quiltservertools.ledger.database.DatabaseManager
import com.github.quiltservertools.ledger.logInfo
import com.github.quiltservertools.ledger.logWarn
import com.github.quiltservertools.ledger.utility.QueryJobs
import com.github.quiltservertools.ledger.utility.Sources
import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.guard
import com.github.quiltservertools.ledger.utility.literal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.server.ServerStoppingEvent
import net.neoforged.neoforge.event.tick.ServerTickEvent
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.ceil
import kotlin.math.max
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

enum class RollbackChoice {
    CONFIRM,
    BLOCKS,
    MOBS,
    ONLY_MOBS
}

class RollbackHistory(
    val type: Preview.Type,
    val undo: Boolean,
    val cancelled: Boolean,
    val applied: List<ActionType>,
    val finishedAt: Long
)

private class SaveJob(val type: Preview.Type, val ids: Set<Int>, val release: Set<Int>, val attempt: Int = 0)

class PendingRollback(
    val source: CommandSourceStack,
    val type: Preview.Type,
    val params: ActionSearchParams,
    val actions: List<ActionType>,
    val mobs: Boolean,
    val expiresAt: Long,
    val previewPlayer: UUID?
)

object RollbackManager {
    private const val BLOCK_PREFIX = "block-"
    private const val TICKS_PER_SECOND = 20
    private const val SAVE_INTERVAL_TICKS = 20
    private const val STOP_SAVE_TIMEOUT_SECONDS = 30
    private const val PERCENT = 100
    private const val NANOS_PER_MILLI = 1_000_000L
    private const val DEFAULT_NANOS_PER_ACTION = 50_000L
    private const val COST_WINDOW = 50_000L
    private const val MIN_COST_SAMPLE = 64

    private const val SAVE_RETRIES = 5
    private const val SAVE_RETRY_SECONDS = 5
    private const val START_WAIT_SECONDS = 10
    private const val HISTORY_MILLIS = 3_600_000L

    private val pending = ConcurrentHashMap<String, PendingRollback>()
    private val running = ConcurrentHashMap<String, RollbackTask>()
    private val starting = ConcurrentHashMap.newKeySet<String>()
    private val history = ConcurrentHashMap<String, RollbackHistory>()
    private val claimed = ConcurrentHashMap.newKeySet<Int>()
    private val unsavedIds = ConcurrentHashMap.newKeySet<Int>()
    private val deferredRelease = ConcurrentHashMap.newKeySet<Int>()
    private val saves = Channel<SaveJob>(Channel.UNLIMITED)
    private val unsavedBatches = AtomicInteger()
    private var serverTicks = 0L
    private var costNanos = 0L
    private var costActions = 0L

    fun register() {
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post::class.java) { guard("RollbackManager") { tick(it.server) } }
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent::class.java) { guard("RollbackManager") { stop() } }
        Ledger.launch {
            for (job in saves) {
                try {
                    if (job.ids.isNotEmpty()) {
                        when (job.type) {
                            Preview.Type.ROLLBACK -> DatabaseManager.rollbackActions(job.ids)
                            Preview.Type.RESTORE -> DatabaseManager.restoreActions(job.ids)
                        }
                        unsavedIds.removeAll(job.ids)
                        claimed.removeAll(job.ids.filter { deferredRelease.remove(it) }.toSet())
                    }
                    val (blocked, free) = job.release.partition { it in unsavedIds }
                    deferredRelease.addAll(blocked)
                    claimed.removeAll(free.toSet())
                } catch (e: Exception) {
                    if (job.attempt < SAVE_RETRIES) {
                        logWarn("Failed to save rollback state for ${job.ids.size} actions, retrying", e)
                        unsavedBatches.incrementAndGet()
                        Ledger.launch {
                            delay(SAVE_RETRY_SECONDS.seconds)
                            saves.send(SaveJob(job.type, job.ids, job.release, job.attempt + 1))
                        }
                    } else {
                        logWarn(
                            "Failed to save rollback state for ${job.ids.size} actions, " +
                                "they stay locked until the server restarts",
                            e
                        )
                    }
                } finally {
                    unsavedBatches.decrementAndGet()
                }
            }
        }
    }

    fun isMob(action: ActionType) = action is MobActionType

    fun canApply(action: ActionType): Boolean = when {
        action is PlayerDeathActionType -> false
        action is ContraptionMoveActionType -> false
        action is ItemChangeActionType && action.sourceName == Sources.DISPENSER -> false
        else -> true
    }

    fun isBlock(action: ActionType) = action.identifier.startsWith(BLOCK_PREFIX)

    fun select(actions: List<ActionType>, choice: RollbackChoice, mobs: Boolean): List<ActionType> {
        val applicable = actions.filterNot { it is PlayerDeathActionType }
        return when (choice) {
            RollbackChoice.CONFIRM -> if (mobs) applicable else applicable.filterNot { isMob(it) }
            RollbackChoice.BLOCKS -> applicable.filter { isBlock(it) }
            RollbackChoice.MOBS -> applicable.filter { isBlock(it) || isMob(it) }
            RollbackChoice.ONLY_MOBS -> applicable.filter { isMob(it) }
        }
    }

    fun prepare(
        source: CommandSourceStack,
        type: Preview.Type,
        params: ActionSearchParams,
        mobs: Boolean,
        previewPlayer: ServerPlayer?
    ) {
        QueryJobs.launch(source) {
            val actions = load(source, type, params)?.filter { canApply(it) } ?: return@launch

            if (actions.isEmpty()) {
                source.server.execute { source.sendFailure(Component.translatable("error.ledger.command.no_results")) }
                return@launch
            }

            val timeout = max(1, Ledger.config[RollbackSpec.confirmTimeoutSeconds])
            source.server.execute {
                val entry = PendingRollback(
                    source,
                    type,
                    params,
                    actions,
                    mobs,
                    System.currentTimeMillis() + timeout * MILLIS,
                    previewPlayer?.uuid
                )

                if (previewPlayer != null) {
                    Ledger.previewCache[previewPlayer.uuid]?.cancel(previewPlayer)
                    Ledger.previewCache[previewPlayer.uuid] = Preview(params, actions, previewPlayer, type)
                }

                pending.put(source.textName, entry)?.let { old ->
                    if (old.previewPlayer != entry.previewPlayer) closePreview(source.server, old)
                }
                RollbackSummary.send(source, entry, timeout)
            }
        }
    }

    private suspend fun load(source: CommandSourceStack, type: Preview.Type, params: ActionSearchParams): List<ActionType>? {
        val limit = Ledger.config[RollbackSpec.maxActions]
        val selection = DatabaseManager.selectActions(params, type, limit)
        if (selection.actions == null) {
            val message = Component.translatable(
                "error.ledger.rollback.too_many",
                String.format(Locale.ROOT, "%,d", selection.total),
                String.format(Locale.ROOT, "%,d", limit)
            )
            source.server.execute { source.sendFailure(message) }
            return null
        }
        return selection.actions
    }

    private fun busy(key: String) = running.containsKey(key) || starting.contains(key)

    fun hasPending(source: CommandSourceStack) = pending.containsKey(source.textName)

    fun confirm(source: CommandSourceStack, choice: RollbackChoice): Int {
        val key = source.textName
        val entry = pending[key]
        if (entry == null) {
            source.sendFailure(Component.translatable("error.ledger.rollback.no_pending"))
            return 0
        }
        if (entry.expiresAt < System.currentTimeMillis()) {
            pending.remove(key)
            closePreview(source.server, entry)
            source.sendFailure(Component.translatable("error.ledger.rollback.expired"))
            return 0
        }
        if (busy(key)) {
            source.sendFailure(Component.translatable("error.ledger.rollback.already_running"))
            return 0
        }
        pending.remove(key)
        closePreview(source.server, entry)

        val actions = select(entry.actions, choice, entry.mobs)
        if (actions.isEmpty()) {
            source.sendFailure(Component.translatable("error.ledger.command.no_results"))
            return 0
        }
        begin(source, entry.type, actions, false, null)
        return 1
    }

    fun run(
        source: CommandSourceStack,
        type: Preview.Type,
        params: ActionSearchParams,
        onFinish: (Boolean) -> Unit
    ) {
        val key = source.textName
        if (busy(key)) {
            source.sendFailure(Component.translatable("error.ledger.rollback.already_running"))
            onFinish(false)
            return
        }
        QueryJobs.launch(source) {
            val found = try {
                load(source, type, params)
            } catch (e: CancellationException) {
                source.server.execute { onFinish(false) }
                throw e
            } catch (e: Exception) {
                logWarn("Failed to look up actions for ${source.textName}", e)
                source.server.execute { onFinish(false) }
                return@launch
            }
            if (found == null) {
                source.server.execute { onFinish(false) }
                return@launch
            }
            val actions = select(found.filter { canApply(it) }, RollbackChoice.CONFIRM, false)
            source.server.execute {
                if (actions.isEmpty()) {
                    source.sendFailure(Component.translatable("error.ledger.command.no_results"))
                    onFinish(true)
                } else if (busy(key)) {
                    source.sendFailure(Component.translatable("error.ledger.rollback.already_running"))
                    onFinish(false)
                } else {
                    begin(source, type, actions, false, onFinish)
                }
            }
        }
    }

    private fun begin(
        source: CommandSourceStack,
        type: Preview.Type,
        actions: List<ActionType>,
        undo: Boolean,
        onFinish: ((Boolean) -> Unit)?
    ) {
        val key = source.textName
        starting.add(key)
        Ledger.launch {
            var mine: Set<Int> = emptySet()
            try {
                withTimeoutOrNull(START_WAIT_SECONDS.seconds) {
                    while (unsavedBatches.get() > 0) delay(WAIT_MILLIS.milliseconds)
                }
                mine = actions.mapTo(HashSet()) { it.id }.filterTo(HashSet()) { claimed.add(it) }
                val current = DatabaseManager.filterByRolledBack(mine, type == Preview.Type.RESTORE)
                claimed.removeAll(mine - current)
                val usable = actions.filter { it.id in current }
                val skipped = actions.size - usable.size
                source.server.execute {
                    starting.remove(key)
                    if (skipped > 0) {
                        source.sendSuccess(
                            {
                                Component.translatable(
                                    "text.ledger.rollback.skipped",
                                    skipped.toString().literal().setStyle(TextColorPallet.secondary)
                                ).setStyle(TextColorPallet.light)
                            },
                            false
                        )
                    }
                    if (usable.isEmpty()) {
                        source.sendFailure(Component.translatable("error.ledger.command.no_results"))
                        onFinish?.invoke(true)
                    } else {
                        start(source, type, usable, undo, onFinish)
                    }
                }
            } catch (e: Exception) {
                claimed.removeAll(mine)
                starting.remove(key)
                logWarn("Failed to start ${type.name.lowercase()} for ${source.textName}", e)
                source.server.execute {
                    source.sendFailure(Component.translatable("error.ledger.rollback.start_failed"))
                    onFinish?.invoke(false)
                }
            }
        }
    }

    fun discard(source: CommandSourceStack, quiet: Boolean): Int {
        val entry = pending.remove(source.textName)
        if (entry == null) {
            if (!quiet) source.sendFailure(Component.translatable("error.ledger.rollback.no_pending"))
            return 0
        }
        closePreview(source.server, entry)
        if (!quiet) {
            source.sendSuccess(
                { Component.translatable("text.ledger.rollback.discarded").setStyle(TextColorPallet.primary) },
                false
            )
        }
        return 1
    }

    fun cancel(source: CommandSourceStack): Int {
        val key = source.textName
        val task = running.remove(key)
        if (task == null) {
            source.sendFailure(Component.translatable("error.ledger.rollback.not_running"))
            return 0
        }
        task.cancel()
        finish(key, task)
        report(source.server, task)
        return 1
    }

    fun undo(source: CommandSourceStack): Int {
        val key = source.textName
        if (busy(key)) {
            source.sendFailure(Component.translatable("error.ledger.rollback.already_running"))
            return 0
        }
        val last = history[key]
        if (last == null || last.applied.isEmpty()) {
            source.sendFailure(Component.translatable("error.ledger.rollback.nothing_to_undo"))
            return 0
        }
        history.remove(key)
        val type = when (last.type) {
            Preview.Type.ROLLBACK -> Preview.Type.RESTORE
            Preview.Type.RESTORE -> Preview.Type.ROLLBACK
        }
        begin(source, type, last.applied.asReversed().toList(), true, null)
        return 1
    }

    fun status(source: CommandSourceStack): Int {
        source.sendSuccess(
            { Component.translatable("text.ledger.rollback.status.header").setStyle(TextColorPallet.primary) },
            false
        )
        if (running.isEmpty()) {
            source.sendSuccess(
                { Component.translatable("text.ledger.rollback.status.idle").setStyle(TextColorPallet.secondary) },
                false
            )
        }
        for ((owner, task) in running) {
            source.sendSuccess(
                {
                    Component.translatable(
                        "text.ledger.rollback.status.entry",
                        owner.literal().setStyle(TextColorPallet.secondary),
                        progressLine(task)
                    ).setStyle(TextColorPallet.light)
                },
                false
            )
        }
        val pendingEntry = pending[source.textName]
        if (pendingEntry != null) {
            val seconds = max(0L, (pendingEntry.expiresAt - System.currentTimeMillis()) / MILLIS)
            source.sendSuccess(
                {
                    Component.translatable(
                        "text.ledger.rollback.status.pending",
                        label(pendingEntry.type, false),
                        seconds.toString().literal().setStyle(TextColorPallet.secondary)
                    ).setStyle(TextColorPallet.light)
                },
                false
            )
        }
        val last = history[source.textName]
        if (last != null) {
            source.sendSuccess(
                {
                    Component.translatable(
                        if (last.cancelled) "text.ledger.rollback.status.last_cancelled" else "text.ledger.rollback.status.last",
                        label(last.type, last.undo),
                        last.applied.size.toString().literal().setStyle(TextColorPallet.secondary)
                    ).setStyle(TextColorPallet.light).append(" ").append(undoButton())
                },
                false
            )
        }
        return 1
    }

    private fun start(
        source: CommandSourceStack,
        type: Preview.Type,
        actions: List<ActionType>,
        undo: Boolean,
        onFinish: ((Boolean) -> Unit)?
    ) {
        val task = RollbackTask(source.textName, source, type, actions, undo, onFinish)
        running[source.textName] = task
        val key = when {
            undo -> "text.ledger.rollback.undo.start"
            type == Preview.Type.ROLLBACK -> "text.ledger.rollback.start"
            else -> "text.ledger.restore.start"
        }
        source.sendSuccess(
            {
                Component.translatable(
                    key,
                    actions.size.toString().literal().setStyle(TextColorPallet.secondary)
                ).setStyle(TextColorPallet.primary)
            },
            true
        )
    }

    private fun tick(server: MinecraftServer) {
        serverTicks++
        if (serverTicks % TICKS_PER_SECOND == 0L) {
            expirePending(server)
            expireHistory()
        }
        if (running.isEmpty()) return

        val limit = max(1, Ledger.config[RollbackSpec.actionsPerTick])
        val interval = max(1, Ledger.config[RollbackSpec.progressIntervalTicks])
        val budget = Ledger.config[RollbackSpec.tickBudgetMillis]
        val deadline = if (budget > 0) System.nanoTime() + budget * NANOS_PER_MILLI else 0L
        val tasks = running.entries.toList()
        val first = if (tasks.isEmpty()) 0 else (serverTicks % tasks.size).toInt()
        for (index in tasks.indices) {
            val (key, task) = tasks[(first + index) % tasks.size]
            val before = task.position
            val started = System.nanoTime()
            task.step(server, limit, deadline)
            recordCost(System.nanoTime() - started, task.position - before)
            if (task.done) {
                running.remove(key)
                finish(key, task)
                report(server, task)
            } else {
                if (task.ticks % SAVE_INTERVAL_TICKS == 0) save(task)
                if (task.ticks % interval == 0) sendProgress(server, task)
            }
        }
    }

    private fun recordCost(nanos: Long, actions: Int) {
        if (actions < MIN_COST_SAMPLE) return
        costNanos += nanos
        costActions += actions
        if (costActions > COST_WINDOW) {
            costNanos /= 2
            costActions /= 2
        }
    }

    fun estimatedPerTick(): Int {
        val limit = max(1, Ledger.config[RollbackSpec.actionsPerTick])
        val budget = Ledger.config[RollbackSpec.tickBudgetMillis]
        if (budget <= 0) return limit
        val nanosPerAction = if (costActions > 0) max(1L, costNanos / costActions) else DEFAULT_NANOS_PER_ACTION
        return (budget * NANOS_PER_MILLI / nanosPerAction).coerceIn(1L, limit.toLong()).toInt()
    }

    private fun expirePending(server: MinecraftServer) {
        val now = System.currentTimeMillis()
        for ((key, entry) in pending) {
            if (entry.expiresAt < now && pending.remove(key, entry)) {
                closePreview(server, entry)
                ownerSource(server, entry.source)?.sendFailure(Component.translatable("error.ledger.rollback.expired"))
            }
        }
    }

    private fun closePreview(server: MinecraftServer, entry: PendingRollback) {
        val uuid = entry.previewPlayer ?: return
        val preview = Ledger.previewCache.remove(uuid) ?: return
        server.playerList.getPlayer(uuid)?.let { preview.cancel(it) }
    }

    private fun expireHistory() {
        val oldest = System.currentTimeMillis() - HISTORY_MILLIS
        history.entries.removeIf { it.value.finishedAt < oldest }
    }

    private fun save(task: RollbackTask, release: Set<Int> = emptySet()) {
        val ids = task.takeUnsaved()
        if (ids.isEmpty() && release.isEmpty()) return
        unsavedIds.addAll(ids)
        unsavedBatches.incrementAndGet()
        saves.trySend(SaveJob(task.type, ids, release))
    }

    private fun finish(key: String, task: RollbackTask) {
        save(task, task.actionIds())
        history[key] = RollbackHistory(task.type, task.undo, task.cancelled, task.applied.toList(), System.currentTimeMillis())
        task.onFinish?.invoke(!task.cancelled)
    }

    private fun stop() {
        pending.clear()
        for ((key, task) in running) {
            task.cancel()
            save(task, task.actionIds())
            running.remove(key)
        }
        starting.clear()
        history.clear()
        try {
            runBlocking {
                withTimeout(STOP_SAVE_TIMEOUT_SECONDS.seconds) {
                    while (unsavedBatches.get() > 0) delay(WAIT_MILLIS.milliseconds)
                }
            }
        } catch (e: TimeoutCancellationException) {
            logWarn("Timed out saving rollback state, ${unsavedBatches.get()} batches were not saved")
        }
    }

    private fun sendProgress(server: MinecraftServer, task: RollbackTask) {
        val line = progressLine(task)
        val player = (task.source.entity as? ServerPlayer)?.let { server.playerList.getPlayer(it.uuid) }
        if (player != null && Ledger.config[RollbackSpec.progressDisplay].equals("actionbar", true)) {
            player.displayClientMessage(line, true)
        } else {
            ownerSource(server, task.source)?.sendSuccess({ line }, false)
        }
    }

    private fun progressLine(task: RollbackTask): MutableComponent {
        val percent = if (task.total == 0) PERCENT else task.position * PERCENT / task.total
        val etaTicks = if (task.position > 0 && task.ticks > 0) {
            ceil(task.remaining.toDouble() * task.ticks / task.position).toLong()
        } else {
            val rate = estimatedPerTick()
            (task.remaining + rate - 1L) / rate
        }
        return Component.translatable(
            "text.ledger.rollback.progress",
            label(task.type, task.undo),
            task.position.toString().literal().setStyle(TextColorPallet.secondary),
            task.total.toString().literal().setStyle(TextColorPallet.secondary),
            "$percent%".literal().setStyle(TextColorPallet.secondaryVariant),
            task.remaining.toString().literal().setStyle(TextColorPallet.secondary),
            formatTicks(etaTicks).literal().setStyle(TextColorPallet.secondaryVariant),
            task.failed.toString().literal().setStyle(TextColorPallet.secondary)
        ).setStyle(TextColorPallet.primary)
    }

    private fun report(server: MinecraftServer, task: RollbackTask) {
        val target = ownerSource(server, task.source)
        val failKey = when (task.type) {
            Preview.Type.ROLLBACK -> "text.ledger.rollback.fail"
            Preview.Type.RESTORE -> "text.ledger.restore.fail"
        }
        val finishKey = when {
            task.cancelled -> "text.ledger.rollback.cancelled"
            task.undo -> "text.ledger.rollback.undo.finish"
            task.type == Preview.Type.ROLLBACK -> "text.ledger.rollback.finish"
            else -> "text.ledger.restore.finish"
        }
        val summary = Component.translatable(
            "text.ledger.rollback.result",
            label(task.type, task.undo),
            task.applied.size.toString().literal().setStyle(TextColorPallet.secondary),
            task.failed.toString().literal().setStyle(TextColorPallet.secondary),
            task.remaining.toString().literal().setStyle(TextColorPallet.secondary)
        ).setStyle(TextColorPallet.light)

        if (target == null) {
            logInfo(
                "${task.owner}'s ${task.type.name.lowercase()} ended: ${task.applied.size} applied, " +
                    "${task.failed} failed, ${task.remaining} not applied"
            )
            return
        }

        for ((identifier, count) in task.fails) {
            target.sendSuccess(
                { Component.translatable(failKey, identifier, count).setStyle(TextColorPallet.secondary) },
                true
            )
        }
        target.sendSuccess(
            { Component.translatable(finishKey, task.total).setStyle(TextColorPallet.primary) },
            true
        )
        val withUndo = summary.copy()
        if (task.applied.isNotEmpty()) withUndo.append(" ").append(undoButton())
        target.sendSuccess({ withUndo }, false)
    }

    fun label(type: Preview.Type, undo: Boolean): Component = Component.translatable(
        when {
            undo -> "text.ledger.task.undo"
            type == Preview.Type.ROLLBACK -> "text.ledger.task.rollback"
            else -> "text.ledger.task.restore"
        }
    ).setStyle(TextColorPallet.secondaryVariant)

    private fun undoButton(): Component = Component.translatable("text.ledger.rollback.button.undo")
        .setStyle(
            TextColorPallet.secondaryVariant.withBold(true)
                .withClickEvent(ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lg rollback undo"))
                .withHoverEvent(
                    HoverEvent(
                        HoverEvent.Action.SHOW_TEXT,
                        Component.translatable("text.ledger.rollback.button.undo.hover")
                    )
                )
        )

    private fun ownerSource(server: MinecraftServer, source: CommandSourceStack): CommandSourceStack? {
        val entity = source.entity
        if (entity is ServerPlayer) {
            return server.playerList.getPlayer(entity.uuid)?.createCommandSourceStack()
        }
        return source
    }

    fun formatTicks(ticks: Long): String {
        val seconds = (ticks + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND
        return if (seconds >= SECONDS_PER_MINUTE) {
            "${seconds / SECONDS_PER_MINUTE}m ${seconds % SECONDS_PER_MINUTE}s"
        } else {
            "${seconds}s"
        }
    }

    private const val MILLIS = 1000L
    private const val WAIT_MILLIS = 100
    private const val SECONDS_PER_MINUTE = 60
}
