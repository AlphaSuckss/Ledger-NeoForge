package com.github.quiltservertools.ledger.commands.subcommands

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.commands.BuildableCommand
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.commands.arguments.SearchParamArgument
import com.github.quiltservertools.ledger.config.maxSearchRadius
import com.github.quiltservertools.ledger.platform.Permissions
import com.github.quiltservertools.ledger.utility.Context
import com.github.quiltservertools.ledger.utility.LiteralNode
import com.github.quiltservertools.ledger.utility.literal
import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType
import net.minecraft.commands.Commands.argument
import net.minecraft.commands.Commands.literal
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component

object LookupCommand : BuildableCommand {
    override fun build(): LiteralNode =
        literal("lookup")
            .requires(Permissions.require("ledger.commands.lookup", CommandConsts.PERMISSION_LEVEL))
            .then(
                argument("radius", IntegerArgumentType.integer(1))
                    .executes { lookup(it, "") }
                    .then(
                        SearchParamArgument.argument("params")
                            .executes { lookup(it, StringArgumentType.getString(it, "params")) }
                    )
            )
            .build()

    private fun lookup(context: Context, filters: String): Int {
        val source = context.source
        val radius = IntegerArgumentType.getInteger(context, "radius")
        val maxRadius = Ledger.config.maxSearchRadius()
        if (radius > maxRadius) {
            throw SimpleCommandExceptionType(
                Component.translatable("error.ledger.unspecific.range_to_big", maxRadius)
            ).create()
        }

        val center = BlockPos.containing(source.position)
        val params = SearchParamArgument.get("$filters radius:$radius", source)
        return SearchCommand.search(
            source,
            params,
            Component.translatable(
                "text.ledger.header.lookup",
                radius.toString().literal(),
                "${center.x} ${center.y} ${center.z}".literal()
            )
        )
    }
}
