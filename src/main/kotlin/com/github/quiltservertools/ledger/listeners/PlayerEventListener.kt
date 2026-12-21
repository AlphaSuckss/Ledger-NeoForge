package com.github.quiltservertools.ledger.listeners

import com.github.quiltservertools.ledger.Ledger
import com.github.quiltservertools.ledger.actionutils.ActionFactory
import com.github.quiltservertools.ledger.callbacks.BookEditCallback
import com.github.quiltservertools.ledger.callbacks.ItemDropCallback
import com.github.quiltservertools.ledger.callbacks.ItemPickUpCallback
import com.github.quiltservertools.ledger.database.ActionQueueService
import com.github.quiltservertools.ledger.database.DatabaseManager
import com.github.quiltservertools.ledger.network.Networking.disableNetworking
import com.github.quiltservertools.ledger.platform.PlayerBlockBreakCallback
import com.github.quiltservertools.ledger.utility.Guard
import com.github.quiltservertools.ledger.utility.LoggingContext
import com.github.quiltservertools.ledger.utility.guard
import com.github.quiltservertools.ledger.utility.inspectBlock
import com.github.quiltservertools.ledger.utility.isInspecting
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraftforge.event.entity.player.PlayerEvent
import net.minecraftforge.event.entity.player.PlayerInteractEvent
import kotlinx.coroutines.launch
import java.util.function.Consumer
import java.util.function.Predicate

fun registerPlayerListeners() {
    PlayerBlockBreakCallback.AFTER.register(::onBlockBreak)
    PlayerEvent.PlayerLoggedInEvent.BUS.addListener(Consumer { guard("PlayerEventListener") { onJoin(it.entity as ServerPlayer) } })
    PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(Consumer { guard("PlayerEventListener") { onLeave(it.entity as ServerPlayer) } })
    PlayerInteractEvent.LeftClickBlock.BUS.addListener(Predicate { event -> Guard.call("PlayerEventListener.onBlockAttack", false) { onBlockAttack(event) } })
    PlayerInteractEvent.RightClickBlock.BUS.addListener(Predicate { event -> Guard.call("PlayerEventListener.onUseBlock", false) { onUseBlock(event) } })
    ItemPickUpCallback.EVENT.register(::onItemPickUp)
    ItemDropCallback.EVENT.register(::onItemDrop)
    BookEditCallback.EVENT.register(::onBookEdit)
}

fun onLeave(player: ServerPlayer) {
    player.disableNetworking()
}

private fun onUseBlock(event: PlayerInteractEvent.RightClickBlock): Boolean {
    if (event.level.isClientSide) return false
    val player = event.entity as? ServerPlayer ?: return false

    if (player.isInspecting() && event.hand == InteractionHand.MAIN_HAND) {
        val blockHitResult = event.hitVec
        player.createCommandSourceStack().inspectBlock(blockHitResult.blockPos.relative(blockHitResult.direction))
        event.cancellationResult = InteractionResult.SUCCESS
        return true
    }
    return false
}

private fun onBlockAttack(event: PlayerInteractEvent.LeftClickBlock): Boolean {
    val world = event.level
    if (world.isClientSide) return false
    if (event.action != PlayerInteractEvent.LeftClickBlock.Action.START) return false
    val player = event.entity as? ServerPlayer ?: return false

    if (player.isInspecting()) {
        val pos = event.pos
        player.createCommandSourceStack().inspectBlock(pos)
        player.connection.send(ClientboundBlockUpdatePacket(world, pos))
        world.getBlockEntity(pos)?.updatePacket?.let { player.connection.send(it) }
        return true
    }
    return false
}

private fun onJoin(player: ServerPlayer) {
    Ledger.launch {
        DatabaseManager.logPlayer(player.uuid, player.scoreboardName)
    }
}

private fun onBlockPlace(
    world: Level,
    player: Player,
    pos: BlockPos,
    state: BlockState,
    context: BlockPlaceContext?,
    blockEntity: BlockEntity?
) {
    ActionQueueService.addToQueue(
        ActionFactory.blockPlaceAction(
            world,
            pos,
            state,
            player,
            blockEntity
        )
    )
}

private fun onBlockBreak(
    world: Level,
    player: Player,
    pos: BlockPos,
    state: BlockState,
    blockEntity: BlockEntity?
) {
    ActionQueueService.addToQueue(
        ActionFactory.blockBreakAction(
            world,
            pos,
            state,
            player,
            blockEntity
        )
    )
}

private fun onItemPickUp(
    entity: ItemEntity,
    player: Player
) {
    ActionQueueService.addToQueue(ActionFactory.itemPickUpAction(entity, player))
}

private fun onItemDrop(
    entity: ItemEntity,
    player: Player
) {
    ActionQueueService.addToQueue(ActionFactory.itemDropAction(entity, player))
}

private fun onBookEdit(
    player: Player,
    oldStack: ItemStack,
    newStack: ItemStack
) {
    if (!LoggingContext.bookEdits()) return
    ActionQueueService.addToQueue(ActionFactory.bookEditAction(player, oldStack, newStack))
}
