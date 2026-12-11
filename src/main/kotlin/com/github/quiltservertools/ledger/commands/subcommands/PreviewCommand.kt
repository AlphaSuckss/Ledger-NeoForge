package com.github.quiltservertools.ledger.commands.subcommands

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.actionutils.ActionSearchParams
import com.github.quiltservertools.ledger.actionutils.Preview
import com.github.quiltservertools.ledger.actionutils.RollbackChoice
import com.github.quiltservertools.ledger.actionutils.RollbackManager
import com.github.quiltservertools.ledger.commands.BuildableCommand
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.commands.arguments.SearchParamArgument
import com.github.quiltservertools.ledger.platform.Permissions
import com.github.quiltservertools.ledger.utility.Context
import com.github.quiltservertools.ledger.utility.LiteralNode
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component

object PreviewCommand : BuildableCommand {
    override fun build(): LiteralNode {
        return Commands.literal("preview")
            .requires(Permissions.require("ledger.commands.preview", CommandConsts.PERMISSION_LEVEL))
            .then(
                Commands.literal("rollback")
                .then(
                    SearchParamArgument.argument(CommandConsts.PARAMS)
                        .executes {
                            val (params, mobs) = RollbackCommand.readParams(it)
                            preview(it, params, Preview.Type.ROLLBACK, mobs)
                        }
                )
            )
            .then(
                Commands.literal("restore")
                .then(
                    SearchParamArgument.argument(CommandConsts.PARAMS)
                        .executes {
                            val (params, mobs) = RollbackCommand.readParams(it)
                            preview(it, params, Preview.Type.RESTORE, mobs)
                        }
                )
            )
            .then(Commands.literal("apply").executes { apply(it) })
            .then(Commands.literal("cancel").executes { cancel(it) })
            .build()
    }

    private fun preview(context: Context, params: ActionSearchParams, type: Preview.Type, mobs: Boolean): Int {
        val source = context.source
        val player = source.playerOrException
        params.ensureSpecific()
        RollbackManager.prepare(source, type, params, mobs, player)
        return 1
    }

    private fun apply(context: Context): Int {
        val uuid = context.source.playerOrException.uuid

        if (Ledger.previewCache.containsKey(uuid)) {
            if (RollbackManager.hasPending(context.source)) {
                return RollbackManager.confirm(context.source, RollbackChoice.CONFIRM)
            }
            Ledger.previewCache.remove(uuid)?.apply(context)
        } else {
            context.source.sendFailure(Component.translatable("error.ledger.no_preview"))
            return -1
        }

        return 1
    }

    private fun cancel(context: Context): Int {
        val uuid = context.source.playerOrException.uuid

        if (Ledger.previewCache.containsKey(uuid)) {
            Ledger.previewCache[uuid]?.cancel(context.source.playerOrException)
            Ledger.previewCache.remove(uuid)
            RollbackManager.discard(context.source, true)
        } else {
            context.source.sendFailure(Component.translatable("error.ledger.no_preview"))
            return -1
        }

        return 1
    }
}
