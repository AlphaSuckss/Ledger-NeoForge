package com.github.quiltservertools.ledger.commands.subcommands

import com.github.quiltservertools.ledger.commands.BuildableCommand
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.platform.Permissions
import com.github.quiltservertools.ledger.utility.Context
import com.github.quiltservertools.ledger.utility.DebugLogger
import com.github.quiltservertools.ledger.utility.LiteralNode
import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.translate
import net.minecraft.ChatFormatting
import net.minecraft.commands.Commands.literal
import net.minecraft.network.chat.Component

object DebugCommand : BuildableCommand {
    override fun build(): LiteralNode =
        literal("debug")
            .requires(Permissions.require("ledger.commands.debug", CommandConsts.OP_PERMISSION_LEVEL))
            .executes { status(it) }
            .then(literal("on").executes { set(it, true) })
            .then(literal("off").executes { set(it, false) })
            .build()

    private fun set(context: Context, enabled: Boolean): Int {
        DebugLogger.setEnabled(enabled)
        return status(context)
    }

    private fun status(context: Context): Int {
        val state = if (DebugLogger.enabled) {
            "text.ledger.inspect.on".translate().withStyle(ChatFormatting.GREEN)
        } else {
            "text.ledger.inspect.off".translate().withStyle(ChatFormatting.RED)
        }
        context.source.sendSuccess(
            { Component.translatable("text.ledger.debug.toggle", state).setStyle(TextColorPallet.secondary) },
            true
        )
        return 1
    }
}
