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
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(BedBlock.class)
public abstract class BedBlockMixin {
    @Unique
    private BlockEntity oldBlockEntity = null;

    @Inject(method = "playerWillDestroy", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"), locals = LocalCapture.CAPTURE_FAILEXCEPTION)
    public void storeBlockEntity(Level world, BlockPos pos, BlockState state, Player player, CallbackInfo ci, BedPart bedPart, BlockPos blockPos, BlockState blockState) {
        try {
            oldBlockEntity = world.getBlockEntity(blockPos);
        } catch (Throwable t) {
            oldBlockEntity = null;
            Guard.report("BedBlockMixin", t);
        }
    }

    @Inject(method = "playerWillDestroy", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", shift = At.Shift.AFTER), locals = LocalCapture.CAPTURE_FAILEXCEPTION)
    public void logBedBreak(Level world, BlockPos pos, BlockState state, Player player, CallbackInfo ci, BedPart bedPart, BlockPos blockPos, BlockState blockState) {
        try {
            if (LoggingContext.multiBlocks()) return;
            BlockBreakCallback.EVENT.invoker().breakBlock(world, blockPos, blockState, oldBlockEntity, player);
        } catch (Throwable t) {
            Guard.report("BedBlockMixin", t);
        }
    }

    @WrapOperation(method = "use", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean logBedExplosion(Level world, BlockPos removedPos, boolean isMoving, Operation<Boolean> original, BlockState useState, Level useWorld, BlockPos usePos, Player player) {
        BlockPos previousPart = LoggingContext.getBrokenPart();
        BlockState removedState = null;
        BlockEntity removedBlockEntity = null;
        try {
            removedState = world.getBlockState(removedPos);
            removedBlockEntity = BlockContents.snapshot(world, world.getBlockEntity(removedPos));
            LoggingContext.setBrokenPart(LoggingContext.multiBlocks() ? MultiBlockLogging.otherPartPos(removedState, removedPos) : null);
        } catch (Throwable t) {
            Guard.report("BedBlockMixin", t);
        }
        boolean removed;
        try {
            removed = original.call(world, removedPos, isMoving);
        } finally {
            LoggingContext.setBrokenPart(previousPart);
        }
        if (removed && removedState != null && !world.isClientSide) {
            try {
                BlockBreakCallback.EVENT.invoker().breakBlock(world, removedPos.immutable(), removedState, removedBlockEntity, Sources.INTERACT, player);
                MultiBlockLogging.logBrokenPart(world, removedPos, removedState, Sources.INTERACT, player);
            } catch (Throwable t) {
                Guard.report("BedBlockMixin", t);
            }
        }
        return removed;
    }
}
