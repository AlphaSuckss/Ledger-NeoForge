package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.actions.ActionType
import net.minecraftforge.fml.loading.FMLPaths
import java.io.BufferedWriter
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

object DebugLogger {
    private const val EXTRA_LIMIT = 256
    private const val MAX_PENDING = 100_000
    private const val FLUSH_MILLIS = 1000L

    @Volatile
    var enabled = false
        private set

    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    private val directory = FMLPaths.GAMEDIR.get().resolve("logs").resolve("neo-ledger-debug")
    private val pending = LinkedBlockingQueue<Pair<LocalTime, ActionType>>(MAX_PENDING)

    @Volatile
    private var dropped = 0
    private var writerThread: Thread? = null
    private var file: BufferedWriter? = null
    private var fileDate: LocalDate? = null

    @Synchronized
    fun setEnabled(value: Boolean) {
        enabled = value
        if (value && writerThread == null) {
            writerThread = LedgerThreads.factory("Neo-Ledger debug log").newThread(::run).apply { start() }
        }
        Ledger.logger.info(
            "Neo-Ledger debug logging ${if (value) "enabled, writing to $directory" else "disabled"}"
        )
    }

    fun log(action: ActionType) {
        if (!enabled) return
        if (!pending.offer(LocalTime.now() to action)) dropped++
    }

    private fun run() {
        val batch = ArrayList<Pair<LocalTime, ActionType>>()
        while (true) {
            try {
                val first = pending.poll(FLUSH_MILLIS, TimeUnit.MILLISECONDS)
                if (first == null) {
                    if (!enabled) closeFile()
                    continue
                }
                batch.add(first)
                pending.drainTo(batch)
                write(batch)
                batch.clear()
            } catch (_: InterruptedException) {
                return
            } catch (e: Exception) {
                batch.clear()
                Ledger.logger.warn("Failed to write Neo-Ledger debug log", e)
            }
        }
    }

    private fun write(batch: List<Pair<LocalTime, ActionType>>) {
        val writer = writer() ?: return
        for ((time, action) in batch) {
            writer.write("[${time.format(timeFormat)}] ${describe(action)}\n")
        }
        val lost = dropped
        if (lost > 0) {
            dropped = 0
            writer.write("[${LocalTime.now().format(timeFormat)}] $lost lines skipped, the debug log fell behind\n")
        }
        writer.flush()
    }

    private fun writer(): BufferedWriter? {
        val today = LocalDate.now(ZoneId.systemDefault())
        if (file != null && fileDate == today) return file
        closeFile()
        return try {
            Files.createDirectories(directory)
            Files.newBufferedWriter(
                directory.resolve("$today.log"),
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
            ).also {
                file = it
                fileDate = today
            }
        } catch (e: IOException) {
            Ledger.logger.warn("Failed to open Neo-Ledger debug log", e)
            null
        }
    }

    private fun closeFile() {
        try {
            file?.close()
        } catch (_: IOException) {
        }
        file = null
        fileDate = null
    }

    private fun describe(action: ActionType): String {
        val profile = action.sourceProfile
        val player = if (profile != null) " player=${profile.name}/${profile.id}" else ""
        val old = if (action.oldObjectIdentifier != action.objectIdentifier) " old=${action.oldObjectIdentifier}" else ""
        val extra = action.extraData?.let { " extra=${it.take(EXTRA_LIMIT)}" } ?: ""
        return "${action.identifier} source=@${action.sourceName}$player object=${action.objectIdentifier}$old " +
            "at ${action.world} ${action.pos.x} ${action.pos.y} ${action.pos.z}$extra"
    }
}
