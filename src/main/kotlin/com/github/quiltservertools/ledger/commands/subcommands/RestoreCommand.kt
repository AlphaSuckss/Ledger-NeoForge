package com.github.quiltservertools.ledger.commands.subcommands

import com.github.quiltservertools.ledger.actionutils.ActionSearchParams
import com.github.quiltservertools.ledger.actionutils.Preview
import com.github.quiltservertools.ledger.actionutils.RollbackManager
import com.github.quiltservertools.ledger.commands.BuildableCommand
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.commands.arguments.SearchParamArgument
import com.github.quiltservertools.ledger.platform.Permissions
import com.github.quiltservertools.ledger.utility.Context
import com.github.quiltservertools.ledger.utility.LiteralNode
import net.minecraft.commands.Commands

object RestoreCommand : BuildableCommand {
    override fun build(): LiteralNode {
        return Commands.literal("restore")
            .requires(Permissions.require("ledger.commands.rollback", CommandConsts.PERMISSION_LEVEL))
            .then(
                SearchParamArgument.argument(CommandConsts.PARAMS)
                    .executes {
                        val (params, mobs) = RollbackCommand.readParams(it)
                        restore(it, params, mobs)
                    }
            )
            .build()
    }

    fun restore(context: Context, params: ActionSearchParams): Int = restore(context, params, false)

    fun restore(context: Context, params: ActionSearchParams, mobs: Boolean): Int {
        params.ensureSpecific()
        RollbackManager.prepare(context.source, Preview.Type.RESTORE, params, mobs, null)
        return 1
    }
}
