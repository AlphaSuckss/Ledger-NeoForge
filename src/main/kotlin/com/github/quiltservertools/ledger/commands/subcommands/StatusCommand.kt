package com.github.quiltservertools.ledger.commands.subcommands

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.commands.BuildableCommand
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.github.quiltservertools.ledger.database.DatabaseManager
import com.github.quiltservertools.ledger.platform.Permissions
import com.github.quiltservertools.ledger.utility.Context
import com.github.quiltservertools.ledger.utility.LiteralNode
import com.github.quiltservertools.ledger.utility.TextColorPallet
import com.github.quiltservertools.ledger.utility.literal
import com.github.quiltservertools.ledger.utility.translate
import net.minecraft.commands.Commands
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component

object StatusCommand : BuildableCommand {
    override fun build(): LiteralNode =
        Commands.literal("status")
            .requires(Permissions.require("ledger.commands.status", CommandConsts.PERMISSION_LEVEL))
            .executes { status(it) }
            .build()

    private fun status(context: Context): Int {
        val source = context.source
        source.sendSystemMessage(
            Component.translatable("text.ledger.header.status")
                .setStyle(TextColorPallet.primary)
        )
        source.sendSystemMessage(
            Component.translatable(
                "text.ledger.status.queue",
                ActionQueueService.size.toString().literal()
                    .setStyle(TextColorPallet.secondaryVariant)
            ).setStyle(TextColorPallet.secondary)
        )
        source.sendSystemMessage(
            Component.translatable(
                "text.ledger.status.version",
                getVersion().literal()
                    .setStyle(TextColorPallet.secondaryVariant)
            ).setStyle(TextColorPallet.secondary)
        )
        source.sendSystemMessage(
            Component.translatable(
                "text.ledger.status.db_type",
                DatabaseManager.databaseType.literal()
                    .setStyle(TextColorPallet.secondaryVariant)
            ).setStyle(TextColorPallet.secondary)
        )
        source.sendSystemMessage(
            Component.translatable(
                "text.ledger.status.source",
                "text.ledger.status.source.view".translate()
                    .setStyle(TextColorPallet.secondaryVariant)
                    .withStyle {
                        it.withClickEvent(
                            ClickEvent(
                                ClickEvent.Action.OPEN_URL,
                                "https://github.com/AlphaSuckss/Ledger-NeoForge"
                            )
                        )
                    }
            ).setStyle(TextColorPallet.secondary)
        )
        source.sendSystemMessage(
            Component.translatable(
                "text.ledger.status.wiki",
                "text.ledger.status.wiki.view".translate()
                    .setStyle(TextColorPallet.secondaryVariant)
                    .withStyle {
                        it.withClickEvent(
                            ClickEvent(
                                ClickEvent.Action.OPEN_URL,
                                "https://alphasuckss.github.io/Neo-Ledger-Docs/"
                            )
                        )
                    }
            ).setStyle(TextColorPallet.secondary)
        )

        return 1
    }

    private fun getVersion() = Ledger.version
}
