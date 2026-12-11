package com.github.quiltservertools.ledger.actions

import com.github.quiltservertools.ledger.actionutils.Preview
import com.github.quiltservertools.ledger.utility.getWorld
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

open class EntityKillActionType : AbstractActionType(), MobActionType {
    override val identifier = "entity-kill"

    override fun getTranslationType() = "entity"

    override fun previewRollback(preview: Preview, player: ServerPlayer) =
        MobActions.previewSpawn(preview, player, player.level().server.getWorld(world), pos, objectIdentifier, extraData)

    override fun previewRestore(preview: Preview, player: ServerPlayer) =
        MobActions.previewRemove(preview, player, player.level().server.getWorld(world), extraData)

    override fun rollback(server: MinecraftServer): Boolean =
        MobActions.spawn(server.getWorld(world), pos, objectIdentifier, extraData)

    override fun restore(server: MinecraftServer): Boolean =
        MobActions.remove(server.getWorld(world), extraData)
}
