package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.utility.BlockContents;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.github.quiltservertools.ledger.utility.MultiBlockLogging;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.StrawBedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StrawBedBlock.class)
public abstract class StrawBedBlockMixin {
    @WrapOperation(method = "destroyOnUse", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/StrawBedBlock;destroyBed(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"))
    private void ledger$logStrawBedUse(StrawBedBlock bed, Level world, BlockPos pos, Operation<Void> original, BlockState useState, Level useWorld, BlockPos usePos, Player player) {
        ledger$destroyAndLog(bed, world, pos, original, player);
    }

    @WrapOperation(method = "destroyOnLeave", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/StrawBedBlock;destroyBed(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"))
    private void ledger$logStrawBedLeave(StrawBedBlock bed, Level world, BlockPos pos, Operation<Void> original, Level leaveWorld, BlockPos leavePos) {
        ledger$destroyAndLog(bed, world, pos, original, LoggingContext.getSleeper());
    }

    @Unique
    private void ledger$destroyAndLog(StrawBedBlock bed, Level world, BlockPos pos, Operation<Void> original, @Nullable Player player) {
        BlockPos previousPart = LoggingContext.getBrokenPart();
        BlockState removedState = null;
        BlockEntity removedBlockEntity = null;
        try {
            removedState = world.getBlockState(pos);
            removedBlockEntity = BlockContents.snapshot(world, world.getBlockEntity(pos));
            LoggingContext.setBrokenPart(LoggingContext.multiBlocks() ? MultiBlockLogging.otherPartPos(removedState, pos) : null);
        } catch (Throwable t) {
            Guard.report("StrawBedBlockMixin", t);
        }
        try {
            original.call(bed, world, pos);
        } finally {
            LoggingContext.setBrokenPart(previousPart);
        }
        if (world.isClientSide() || removedState == null || removedState.isAir()) return;
        try {
            if (!world.getBlockState(pos).isAir()) return;
            BlockBreakCallback.EVENT.invoker().breakBlock(world, pos.immutable(), removedState, removedBlockEntity, Sources.INTERACT, player);
            MultiBlockLogging.logBrokenPart(world, pos, removedState, Sources.INTERACT, player);
        } catch (Throwable t) {
            Guard.report("StrawBedBlockMixin", t);
        }
    }
}
