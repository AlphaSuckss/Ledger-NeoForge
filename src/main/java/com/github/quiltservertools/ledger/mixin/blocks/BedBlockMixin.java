package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.utility.BlockContents;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.github.quiltservertools.ledger.utility.MultiBlockLogging;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BedBlock.class)
public abstract class BedBlockMixin {
    @WrapOperation(method = "destroyOnUse", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean logBedExplosion(Level world, BlockPos removedPos, boolean isMoving, Operation<Boolean> original, BlockState useState, Level useWorld, BlockPos usePos, Player player) {
        BlockState removedState = world.getBlockState(removedPos);
        BlockEntity removedBlockEntity = BlockContents.snapshot(world, world.getBlockEntity(removedPos));
        BlockPos previousPart = LoggingContext.getBrokenPart();
        LoggingContext.setBrokenPart(LoggingContext.multiBlocks() ? MultiBlockLogging.otherPartPos(removedState, removedPos) : null);
        boolean removed;
        try {
            removed = original.call(world, removedPos, isMoving);
        } finally {
            LoggingContext.setBrokenPart(previousPart);
        }
        if (removed && !world.isClientSide()) {
            BlockBreakCallback.EVENT.invoker().breakBlock(world, removedPos.immutable(), removedState, removedBlockEntity, Sources.INTERACT, player);
            MultiBlockLogging.logBrokenPart(world, removedPos, removedState, Sources.INTERACT, player);
        }
        return removed;
    }
}
