package com.github.quiltservertools.ledger.commands.subcommands

import com.github.quiltservertools.ledger.commands.BuildableCommand
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.platform.Permissions
import com.github.quiltservertools.ledger.utility.Context
import com.github.quiltservertools.ledger.utility.LiteralNode
import com.github.quiltservertools.ledger.utility.QueryJobs
import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.literal
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component

object CancelCommand : BuildableCommand {
    override fun build(): LiteralNode =
        Commands.literal("cancel")
            .requires(Permissions.require("ledger.commands.cancel", CommandConsts.PERMISSION_LEVEL))
            .executes { cancel(it) }
            .build()

    private fun cancel(context: Context): Int {
        val source = context.source
        val cancelled = QueryJobs.cancel(source)
        if (cancelled == 0) {
            source.sendFailure(Component.translatable("error.ledger.query.nothing_to_cancel"))
            return 0
        }
        source.sendSuccess(
            {
                Component.translatable(
                    "text.ledger.query.cancelled",
                    cancelled.toString().literal().setStyle(TextColorPallet.secondary)
                ).setStyle(TextColorPallet.primary)
            },
            false
        )
        return cancelled
    }
}
