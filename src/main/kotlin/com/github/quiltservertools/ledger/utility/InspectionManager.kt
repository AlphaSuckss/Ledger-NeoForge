package com.github.quiltservertools.ledger.utility

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.actionutils.ActionSearchParams
import com.github.quiltservertools.ledger.actionutils.SearchResults
import com.github.quiltservertools.ledger.database.DatabaseManager
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.minecraft.ChatFormatting
import net.minecraft.commands.CommandSourceStack
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.BedBlock
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BedPart
import net.minecraft.world.level.block.state.properties.ChestType
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf
import net.minecraft.world.level.levelgen.structure.BoundingBox
import java.util.*
import java.util.concurrent.ConcurrentHashMap

private val inspectingUsers = HashSet<UUID>()

fun Player.isInspecting() = inspectingUsers.contains(this.uuid)

fun Player.inspectOn(): Int {
    inspectingUsers.add(this.uuid)
    this.displayClientMessage(
        Component.translatable(
            "text.ledger.inspect.toggle",
            "text.ledger.inspect.on".translate().withStyle(ChatFormatting.GREEN)
        ).setStyle(TextColorPallet.secondary),
        false
    )

    return 1
}

fun Player.inspectOff(): Int {
    inspectingUsers.remove(this.uuid)
    this.displayClientMessage(
        Component.translatable(
            "text.ledger.inspect.toggle",
            "text.ledger.inspect.off".translate().withStyle(ChatFormatting.RED)
        ).setStyle(TextColorPallet.secondary),
        false
    )

    return 1
}

private const val INSPECT_INTERVAL_MILLIS = 250L

private class InspectRequest(val startedAt: Long, val job: Job)

private val inspectRequests = ConcurrentHashMap<String, InspectRequest>()

fun CommandSourceStack.inspectBlock(pos: BlockPos) {
    val source = this
    val key = source.textName
    val now = System.currentTimeMillis()
    val previous = inspectRequests[key]
    if (previous != null && now - previous.startedAt < INSPECT_INTERVAL_MILLIS) return
    previous?.job?.cancel()

    val contents = BlockContents.describe(source.level, pos)
    var area = BoundingBox(pos)
    val state = source.level.getBlockState(pos)
    if (state.`is`(Blocks.CHEST)) {
        getOtherChestSide(state, pos)?.let {
            area = BoundingBox.fromCorners(pos, it)
        }
    } else if (state.block is DoorBlock) {
        getOtherDoorHalf(state, pos).let {
            area = BoundingBox.fromCorners(pos, it)
        }
    } else if (state.block is BedBlock) {
        getOtherBedPart(state, pos).let {
            area = BoundingBox.fromCorners(pos, it)
        }
    }

    val job = Ledger.launch(start = CoroutineStart.LAZY) {
        val params = ActionSearchParams.build {
            bounds = area
            worlds = mutableSetOf(Negatable.allow(source.level.dimension().identifier()))
        }

        Ledger.searchCache[source.textName] = params

        MessageUtils.warnBusy(source)
        val results = DatabaseManager.searchActions(params, 1)

        if (results.actions.isEmpty()) {
            source.sendFailure(Component.translatable("error.ledger.command.no_results"))
            if (contents.isNotEmpty()) {
                source.sendSuccess(
                    {
                        Component.translatable("text.ledger.header.contents", "${pos.x} ${pos.y} ${pos.z}".literal())
                            .setStyle(TextColorPallet.primary)
                    },
                    false
                )
                contents.forEach { line -> source.sendSuccess({ line }, false) }
            }
            return@launch
        }

        MessageUtils.sendSearchResults(
            source,
            results,
            Component.translatable(
                "text.ledger.header.search.pos",
                "${pos.x} ${pos.y} ${pos.z}".literal()
            ).setStyle(TextColorPallet.primary)
        )
    }
    inspectRequests[key] = InspectRequest(now, job)
    job.start()
}

fun getOtherChestSide(state: BlockState, pos: BlockPos): BlockPos? {
    val type = state.getValue(ChestBlock.TYPE)
    return if (type != ChestType.SINGLE) {
        val facing = state.getValue(ChestBlock.FACING)
        if (type == ChestType.RIGHT) {
            pos.relative(facing.getCounterClockWise(Direction.Axis.Y))
        } else {
            pos.relative(facing.getClockWise(Direction.Axis.Y))
        }
    } else {
        null
    }
}

private fun getOtherDoorHalf(state: BlockState, pos: BlockPos): BlockPos {
    val half = state.getValue(DoorBlock.HALF)
    return if (half == DoubleBlockHalf.LOWER) {
        pos.relative(Direction.UP)
    } else {
        pos.relative(Direction.DOWN)
    }
}

private fun getOtherBedPart(state: BlockState, pos: BlockPos): BlockPos {
    val part = state.getValue(BedBlock.PART)
    val direction = state.getValue(BedBlock.FACING)
    return if (part == BedPart.FOOT) {
        pos.relative(direction)
    } else {
        pos.relative(direction.opposite)
    }
}

suspend fun ServerPlayer.getInspectResults(pos: BlockPos): SearchResults {
    val source = this.createCommandSourceStack()
    val params = ActionSearchParams.build {
        bounds = BoundingBox(pos)
    }

    Ledger.searchCache[source.textName] = params
    MessageUtils.warnBusy(source)
    return DatabaseManager.searchActions(params, 1)
}
