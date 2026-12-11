package com.github.quiltservertools.ledger.actionutils

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.actions.ActionType
import com.github.quiltservertools.ledger.config.RollbackSpec
import com.github.quiltservertools.ledger.config.SearchSpec
import com.github.quiltservertools.ledger.utility.Sources
import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.literal
import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.max
import kotlin.time.ExperimentalTime

object RollbackSummary {
    private const val CONFIRM_COMMAND = "/lg rollback confirm"

    private class Counts(actions: List<ActionType>) {
        var broken = 0
        var placed = 0
        var changed = 0
        var exploded = 0
        var items = 0
        var entities = 0
        var mobs = 0
        var other = 0

        init {
            for (action in actions) {
                when {
                    action.identifier == "block-break" && action.sourceName in Sources.EXPLOSIONS -> exploded++
                    action.identifier == "block-break" -> broken++
                    action.identifier == "block-place" -> placed++
                    action.identifier.startsWith("block-") -> changed++
                    action.identifier.startsWith("item-") -> items++
                    RollbackManager.isMob(action) -> mobs++
                    action.identifier.startsWith("entity-") -> entities++
                    else -> other++
                }
            }
        }
    }

    @OptIn(ExperimentalTime::class)
    fun send(source: CommandSourceStack, entry: PendingRollback, timeoutSeconds: Int) {
        val actions = entry.actions
        val counts = Counts(actions)
        val default = RollbackManager.select(actions, RollbackChoice.CONFIRM, entry.mobs)
        val lines = mutableListOf<Component>()

        lines.add(
            Component.translatable("text.ledger.rollback.summary.header", RollbackManager.label(entry.type, false))
                .setStyle(TextColorPallet.primary)
        )
        lines.add(line("text.ledger.rollback.summary.sources", sources(source, entry.params)))
        lines.add(
            line(
                "text.ledger.rollback.summary.time",
                time(entry.params.after, "text.ledger.rollback.summary.time.start"),
                time(entry.params.before, "text.ledger.rollback.summary.time.now")
            )
        )
        lines.add(line("text.ledger.rollback.summary.area", area(entry.params), worlds(entry.params)))
        lines.add(
            line(
                "text.ledger.rollback.summary.blocks",
                value(counts.broken),
                value(counts.placed),
                value(counts.changed),
                value(counts.exploded)
            )
        )
        lines.add(
            line(
                "text.ledger.rollback.summary.other",
                value(counts.items),
                value(counts.entities),
                value(counts.mobs),
                value(counts.other)
            )
        )
        if (counts.mobs > 0) {
            lines.add(
                Component.translatable(
                    if (entry.mobs) "text.ledger.rollback.summary.mobs_included" else "text.ledger.rollback.summary.mobs_skipped"
                ).setStyle(TextColorPallet.secondaryVariant)
            )
        }

        val perTick = RollbackManager.estimatedPerTick()
        val ticks = (default.size + perTick - 1L) / perTick
        lines.add(
            line(
                "text.ledger.rollback.summary.estimate",
                value(default.size),
                RollbackManager.formatTicks(ticks).literal().setStyle(TextColorPallet.secondary),
                value(perTick)
            )
        )

        val sampleSize = max(0, Ledger.config[RollbackSpec.sampleLines])
        if (sampleSize > 0) {
            lines.add(Component.translatable("text.ledger.rollback.summary.sample").setStyle(TextColorPallet.primary))
            actions.take(sampleSize).forEach { lines.add(it.getMessage(source)) }
            if (actions.size > sampleSize) {
                lines.add(line("text.ledger.rollback.summary.more", value(actions.size - sampleSize)))
            }
        }

        lines.add(buttons(counts.mobs > 0, entry.mobs, timeoutSeconds))

        lines.forEach { text -> source.sendSuccess({ text }, false) }
    }

    private fun buttons(hasMobs: Boolean, mobsFlag: Boolean, timeoutSeconds: Int): Component {
        val row = "".literal()
        row.append(
            button(
                "text.ledger.rollback.button.confirm",
                if (mobsFlag) "text.ledger.rollback.button.confirm.hover_mobs" else "text.ledger.rollback.button.confirm.hover",
                CONFIRM_COMMAND,
                TextColorPallet.secondary
            )
        )
        row.append(" ")
        row.append(
            button(
                "text.ledger.rollback.button.blocks",
                "text.ledger.rollback.button.blocks.hover",
                "$CONFIRM_COMMAND blocks",
                TextColorPallet.primaryVariant
            )
        )
        if (hasMobs) {
            row.append(" ")
            row.append(
                button(
                    "text.ledger.rollback.button.mobs",
                    "text.ledger.rollback.button.mobs.hover",
                    "$CONFIRM_COMMAND mobs",
                    TextColorPallet.secondaryVariant
                )
            )
            row.append(" ")
            row.append(
                button(
                    "text.ledger.rollback.button.only_mobs",
                    "text.ledger.rollback.button.only_mobs.hover",
                    "$CONFIRM_COMMAND onlymobs",
                    TextColorPallet.secondaryVariant
                )
            )
        }
        row.append(" ")
        row.append(
            button(
                "text.ledger.rollback.button.cancel",
                "text.ledger.rollback.button.cancel.hover",
                "/lg rollback discard",
                TextColorPallet.light
            )
        )
        row.append(" ")
        row.append(
            Component.translatable("text.ledger.rollback.summary.expires", value(timeoutSeconds))
                .setStyle(TextColorPallet.light)
        )
        return row
    }

    private fun button(key: String, hover: String, command: String, style: Style): Component =
        Component.translatable(key).setStyle(
            style.withBold(true)
                .withClickEvent(ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable(hover)))
        )

    private fun line(key: String, vararg args: Component): Component =
        Component.translatable(key, *args).setStyle(TextColorPallet.light)

    private fun value(number: Int): MutableComponent = number.toString().literal().setStyle(TextColorPallet.secondary)

    private fun sources(source: CommandSourceStack, params: ActionSearchParams): Component {
        val names = mutableListOf<String>()
        params.sourcePlayerIds?.forEach { entry ->
            val profile = source.server.profileCache?.get(entry.property)?.orElse(null)
            val name = profile?.name ?: entry.property.toString()
            names.add(if (entry.allowed) name else "!$name")
        }
        params.sourceNames?.forEach { entry ->
            names.add(if (entry.allowed) "@${entry.property}" else "!@${entry.property}")
        }
        if (names.isEmpty()) {
            return Component.translatable("text.ledger.rollback.summary.anyone").setStyle(TextColorPallet.secondary)
        }
        return names.joinToString(", ").literal().setStyle(TextColorPallet.secondary)
    }

    private fun time(instant: Instant?, fallback: String): Component {
        if (instant == null) return Component.translatable(fallback).setStyle(TextColorPallet.secondary)
        val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
        return formatter.format(instant.atZone(Ledger.config[SearchSpec.timeZone])).literal()
            .setStyle(TextColorPallet.secondary)
    }

    private fun area(params: ActionSearchParams): Component {
        val bounds = params.bounds
            ?: return Component.translatable("text.ledger.rollback.summary.anywhere").setStyle(TextColorPallet.secondary)
        val radius = (max(bounds.xSpan, max(bounds.ySpan, bounds.zSpan)) + 1) / 2
        val center = bounds.center
        return Component.translatable(
            "text.ledger.rollback.summary.radius",
            value(radius),
            "${center.x} ${center.y} ${center.z}".literal().setStyle(TextColorPallet.secondary)
        )
    }

    private fun worlds(params: ActionSearchParams): Component {
        val worlds = params.worlds
        if (worlds.isNullOrEmpty()) {
            return Component.translatable("text.ledger.rollback.summary.all_worlds").setStyle(TextColorPallet.secondary)
        }
        return worlds.joinToString(", ") { if (it.allowed) it.property.toString() else "!${it.property}" }
            .literal().setStyle(TextColorPallet.secondary)
    }
}
