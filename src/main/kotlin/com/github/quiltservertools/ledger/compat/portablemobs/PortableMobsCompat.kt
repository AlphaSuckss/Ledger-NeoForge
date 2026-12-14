package com.github.quiltservertools.ledger.compat.portablemobs

import com.github.quiltservertools.ledger.actions.AbstractActionType
import com.github.quiltservertools.ledger.actions.MobActionType
import com.github.quiltservertools.ledger.actions.MobActions
import com.github.quiltservertools.ledger.actionutils.Preview
import com.github.quiltservertools.ledger.compat.Compat
import com.github.quiltservertools.ledger.config.CompatSpec
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.github.quiltservertools.ledger.utility.getWorld
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player

class PortableMobsCaptureActionType : AbstractActionType(), MobActionType {
    override val identifier = "mob-capture"

    override fun getTranslationType() = "entity"

    override fun previewRollback(preview: Preview, player: ServerPlayer) =
        MobActions.previewSpawn(preview, player, player.server.getWorld(world), pos, objectIdentifier, extraData)

    override fun previewRestore(preview: Preview, player: ServerPlayer) =
        MobActions.previewRemove(preview, player, player.server.getWorld(world), extraData)

    override fun rollback(server: MinecraftServer): Boolean =
        MobActions.spawn(server.getWorld(world), pos, objectIdentifier, extraData)

    override fun restore(server: MinecraftServer): Boolean =
        MobActions.remove(server.getWorld(world), extraData)
}

class PortableMobsReleaseActionType : AbstractActionType(), MobActionType {
    override val identifier = "mob-release"

    override fun getTranslationType() = "entity"

    override fun previewRollback(preview: Preview, player: ServerPlayer) =
        MobActions.previewRemove(preview, player, player.server.getWorld(world), extraData)

    override fun previewRestore(preview: Preview, player: ServerPlayer) =
        MobActions.previewSpawn(preview, player, player.server.getWorld(world), pos, objectIdentifier, extraData)

    override fun rollback(server: MinecraftServer): Boolean =
        MobActions.remove(server.getWorld(world), extraData)

    override fun restore(server: MinecraftServer): Boolean =
        MobActions.spawn(server.getWorld(world), pos, objectIdentifier, extraData)
}

object PortableMobsCompat {
    const val SOURCE = "portablemobs"

    private fun enabled() = Compat.enabled(Compat.PORTABLE_MOBS, CompatSpec.portableMobs)

    @JvmStatic
    fun onCaptured(player: Player, entity: Entity) {
        if (player !is ServerPlayer || entity is Player || entity.level().isClientSide || !enabled()) return
        ActionQueueService.addToQueue(fill(PortableMobsCaptureActionType(), entity, player))
    }

    @JvmStatic
    fun onReleased(player: Player, entity: Entity) {
        if (player !is ServerPlayer || entity.level().isClientSide || !enabled()) return
        ActionQueueService.addToQueue(fill(PortableMobsReleaseActionType(), entity, player))
    }

    private fun fill(action: AbstractActionType, entity: Entity, player: ServerPlayer): AbstractActionType {
        action.pos = entity.blockPosition()
        action.world = entity.level().dimension().location()
        action.objectIdentifier = BuiltInRegistries.ENTITY_TYPE.getKey(entity.type)
        action.oldObjectIdentifier = action.objectIdentifier
        action.sourceName = SOURCE
        action.sourceProfile = player.gameProfile
        action.extraData = entity.saveWithoutId(CompoundTag()).asString
        return action
    }
}
