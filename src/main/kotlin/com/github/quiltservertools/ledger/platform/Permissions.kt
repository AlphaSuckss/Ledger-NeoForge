package com.github.quiltservertools.ledger.platform

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.config.SearchSpec
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.neoforged.neoforge.server.permission.PermissionAPI
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent
import net.neoforged.neoforge.server.permission.nodes.PermissionNode
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes
import java.util.function.Predicate

/**
 * Ledger's permission nodes, through NeoForge's permission API (LuckPerms and other permission mods hook into it).
 * Without a permission mod, each node falls back to an operator level, as the Fabric version did.
 *
 * Nodes Ledger doesn't know (from extensions) fall back to the operator level they are checked with.
 */
object Permissions {
    private val nodes = mutableMapOf<String, PermissionNode<Boolean>>()

    private fun defaultLevels(): Map<String, Int> = mapOf(
        "ledger.commands.root" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.inspect" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.player" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.preview" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.purge" to Ledger.config[SearchSpec.purgePermissionLevel],
        "ledger.commands.rollback" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.search" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.status" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.tp" to CommandConsts.PERMISSION_LEVEL,
        "ledger.networking" to CommandConsts.PERMISSION_LEVEL,
    )

    internal fun gatherNodes(event: PermissionGatherEvent.Nodes) {
        for ((name, level) in defaultLevels()) {
            val node = PermissionNode(
                Ledger.MOD_ID,
                name.removePrefix("${Ledger.MOD_ID}."),
                PermissionTypes.BOOLEAN,
                { player, _, _ -> player != null && player.hasPermissions(level) }
            )
            nodes[name] = node
            event.addNodes(node)
        }
    }

    @JvmStatic
    fun require(permission: String, defaultRequiredLevel: Int): Predicate<CommandSourceStack> =
        Predicate { check(it, permission, defaultRequiredLevel) }

    @JvmStatic
    fun check(source: CommandSourceStack, permission: String, defaultRequiredLevel: Int): Boolean {
        val player = source.entity as? ServerPlayer
        val node = nodes[permission]
        return if (player != null && node != null) {
            PermissionAPI.getPermission(player, node)
        } else {
            source.hasPermission(defaultRequiredLevel)
        }
    }

    @JvmStatic
    fun check(entity: Entity, permission: String, defaultRequiredLevel: Int): Boolean {
        val node = nodes[permission]
        return if (entity is ServerPlayer && node != null) {
            PermissionAPI.getPermission(entity, node)
        } else {
            entity.createCommandSourceStack().hasPermission(defaultRequiredLevel)
        }
    }
}
