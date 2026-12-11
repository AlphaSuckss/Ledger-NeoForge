package com.github.quiltservertools.ledger.commands.subcommands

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
import com.mojang.brigadier.arguments.StringArgumentType
import net.minecraft.commands.Commands

object RollbackCommand : BuildableCommand {
    private const val MOBS_FLAG = "mobs"

    override fun build(): LiteralNode {
        return Commands.literal("rollback")
            .requires(Permissions.require("ledger.commands.rollback", CommandConsts.PERMISSION_LEVEL))
            .then(
                Commands.literal("status")
                    .requires(Permissions.require("ledger.commands.rollback.status", CommandConsts.PERMISSION_LEVEL))
                    .executes { RollbackManager.status(it.source) }
            )
            .then(
                Commands.literal("cancel")
                    .requires(Permissions.require("ledger.commands.rollback.cancel", CommandConsts.PERMISSION_LEVEL))
                    .executes { RollbackManager.cancel(it.source) }
            )
            .then(
                Commands.literal("undo")
                    .requires(Permissions.require("ledger.commands.rollback.undo", CommandConsts.PERMISSION_LEVEL))
                    .executes { RollbackManager.undo(it.source) }
            )
            .then(
                Commands.literal("confirm")
                    .executes { RollbackManager.confirm(it.source, RollbackChoice.CONFIRM) }
                    .then(
                        Commands.literal("blocks")
                            .executes { RollbackManager.confirm(it.source, RollbackChoice.BLOCKS) }
                    )
                    .then(
                        Commands.literal("mobs")
                            .executes { RollbackManager.confirm(it.source, RollbackChoice.MOBS) }
                    )
                    .then(
                        Commands.literal("onlymobs")
                            .executes { RollbackManager.confirm(it.source, RollbackChoice.ONLY_MOBS) }
                    )
            )
            .then(
                Commands.literal("discard")
                    .executes { RollbackManager.discard(it.source, false) }
            )
            .then(
                SearchParamArgument.argument(CommandConsts.PARAMS)
                    .executes {
                        val (params, mobs) = readParams(it)
                        rollback(it, params, mobs)
                    }
            )
            .build()
    }

    fun readParams(context: Context): Pair<ActionSearchParams, Boolean> {
        val words = StringArgumentType.getString(context, CommandConsts.PARAMS).split(' ')
        val mobs = words.any { it.equals(MOBS_FLAG, true) }
        val input = words.filterNot { it.equals(MOBS_FLAG, true) }.joinToString(" ").trim()
        return SearchParamArgument.get(input, context.source) to mobs
    }

    fun rollback(context: Context, params: ActionSearchParams): Int = rollback(context, params, false)

    fun rollback(context: Context, params: ActionSearchParams, mobs: Boolean): Int {
        params.ensureSpecific()
        RollbackManager.prepare(context.source, Preview.Type.ROLLBACK, params, mobs, null)
        return 1
    }
}
