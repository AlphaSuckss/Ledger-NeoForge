package com.github.quiltservertools.ledger.platform

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.commands.CommandConsts
import com.github.quiltservertools.ledger.config.SearchSpec
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.permissions.Permission
import net.minecraft.server.permissions.PermissionLevel
import net.minecraft.server.permissions.PermissionSet
import net.minecraft.world.entity.Entity
import net.neoforged.neoforge.server.permission.PermissionAPI
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent
import net.neoforged.neoforge.server.permission.nodes.PermissionNode
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes
import java.util.function.Predicate

object Permissions {
    private val nodes = mutableMapOf<String, PermissionNode<Boolean>>()

    private fun hasLevel(permissions: PermissionSet, level: Int): Boolean =
        level <= 0 || permissions.hasPermission(Permission.HasCommandLevel(PermissionLevel.byId(level)))

    private fun defaultLevels(): Map<String, Int> = mapOf(
        "ledger.commands.root" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.debug" to CommandConsts.OP_PERMISSION_LEVEL,
        "ledger.commands.inspect" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.lookup" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.player" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.preview" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.purge" to Ledger.config[SearchSpec.purgePermissionLevel],
        "ledger.commands.rollback" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.rollback.status" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.rollback.cancel" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.rollback.undo" to CommandConsts.PERMISSION_LEVEL,
        "ledger.commands.cancel" to CommandConsts.PERMISSION_LEVEL,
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
                { player, _, _ -> player != null && hasLevel(player.permissions(), level) }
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
            hasLevel(source.permissions(), defaultRequiredLevel)
        }
    }

    @JvmStatic
    fun check(entity: Entity, permission: String, defaultRequiredLevel: Int): Boolean {
        val node = nodes[permission]
        return when {
            entity is ServerPlayer && node != null -> PermissionAPI.getPermission(entity, node)
            entity is ServerPlayer -> hasLevel(entity.permissions(), defaultRequiredLevel)
            else -> defaultRequiredLevel <= 0
        }
    }
}
