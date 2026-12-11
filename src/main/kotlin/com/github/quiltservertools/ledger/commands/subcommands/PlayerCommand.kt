package com.github.quiltservertools.ledger.commands.subcommands

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.commands.BuildableCommand
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.commands.arguments.SearchParamArgument
import com.github.quiltservertools.ledger.database.DatabaseManager
import com.github.quiltservertools.ledger.platform.Permissions
import com.github.quiltservertools.ledger.utility.Context
import com.github.quiltservertools.ledger.utility.LiteralNode
import com.github.quiltservertools.ledger.utility.MessageUtils
import com.github.quiltservertools.ledger.utility.Negatable
import com.github.quiltservertools.ledger.utility.literal
import com.mojang.authlib.GameProfile
import com.mojang.brigadier.arguments.StringArgumentType
import kotlinx.coroutines.launch
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands.argument
import net.minecraft.commands.Commands.literal
import net.minecraft.commands.arguments.GameProfileArgument
import net.minecraft.network.chat.Component

object PlayerCommand : BuildableCommand {
    override fun build(): LiteralNode {
        return literal("player")
            .requires(Permissions.require("ledger.commands.player", CommandConsts.PERMISSION_LEVEL))
            .then(
                argument("player", GameProfileArgument.gameProfile())
                    .executes { history(it, "") }
                    .then(
                        literal("info")
                            .executes {
                                lookupPlayer(GameProfileArgument.getGameProfiles(it, "player").map { GameProfile(it.id, it.name) }, it.source)
                            }
                    )
                    .then(
                        SearchParamArgument.argument("params")
                            .executes { history(it, StringArgumentType.getString(it, "params")) }
                    )
            )
            .build()
    }

    private fun history(context: Context, filters: String): Int {
        val source = context.source
        val profiles = GameProfileArgument.getGameProfiles(context, "player")
        val params = SearchParamArgument.get(filters, source)
        val players = profiles.map { Negatable.allow(it.id) }.toMutableSet()
        params.sourcePlayerIds = params.sourcePlayerIds?.apply { addAll(players) } ?: players

        return SearchCommand.search(
            source,
            params,
            Component.translatable(
                "text.ledger.header.player",
                profiles.joinToString(", ") { it.name }.literal()
            )
        )
    }

    private fun lookupPlayer(profiles: Collection<GameProfile>, source: CommandSourceStack): Int {
        Ledger.launch {
            val players = DatabaseManager.searchPlayers(profiles.toSet())
            MessageUtils.sendPlayerMessage(source, players)
        }

        return 1
    }
}
