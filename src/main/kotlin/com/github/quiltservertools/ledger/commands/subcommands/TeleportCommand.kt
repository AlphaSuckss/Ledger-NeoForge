package com.github.quiltservertools.ledger.commands.subcommands

import com.github.quiltservertools.ledger.commands.BuildableCommand
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.platform.Permissions
import com.github.quiltservertools.ledger.utility.Context
import com.github.quiltservertools.ledger.utility.LiteralNode
import net.minecraft.commands.Commands
import net.minecraft.commands.arguments.DimensionArgument
import net.minecraft.commands.arguments.coordinates.Coordinates
import net.minecraft.commands.arguments.coordinates.Vec3Argument
import net.minecraft.server.level.ServerLevel

object TeleportCommand : BuildableCommand {
    override fun build(): LiteralNode =
        Commands.literal("tp")
            .requires(Permissions.require("ledger.commands.tp", CommandConsts.PERMISSION_LEVEL))
            .then(
                Commands.argument("world", DimensionArgument.dimension())
                    .then(
                        Commands.argument("location", Vec3Argument.vec3())
                            .executes {
                                teleport(
                                    it,
                                    DimensionArgument.getDimension(it, "world"),
                                    Vec3Argument.getCoordinates(it, "location")
                                )
                            }
                    )
            )
            .build()

    private fun teleport(context: Context, world: ServerLevel, posArg: Coordinates): Int {
        val player = context.source.playerOrException
        val pos = posArg.getPosition(context.source)
        player.teleportTo(world, pos.x, pos.y, pos.z, emptySet(), player.yRot, player.xRot, true)

        return 1
    }
}
