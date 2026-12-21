package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.callbacks.BlockPlaceCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireBlock.class)
public abstract class FireBlockMixin {
    @Inject(
            method = "tryCatchFire",
            remap = false,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z",
                    remap = true
            )
    )
    private void ledgerBlockBurnBreakInvoker(Level world, BlockPos pos, int spreadFactor, RandomSource random, int currentAge, Direction face, CallbackInfo ci, @Local BlockState blockState) {
        try {
            if (blockState.getBlock() != Blocks.FIRE) {
                BlockBreakCallback.EVENT.invoker().breakBlock(world, pos, blockState, world.getBlockEntity(pos) != null ? world.getBlockEntity(pos) : null, Sources.FIRE);
            }
        } catch (Throwable t) {
            Guard.report("FireBlockMixin", t);
        }
    }

    @Inject(
            method = "tryCatchFire",
            remap = false,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",
                    remap = true
            )
    )
    private void ledgerBlockBurnReplaceInvoker(Level world, BlockPos pos, int spreadFactor, RandomSource random, int currentAge, Direction face, CallbackInfo ci, @Local BlockState blockState) {
        try {
            if (blockState.getBlock() != Blocks.FIRE) {
                BlockBreakCallback.EVENT.invoker().breakBlock(world, pos, blockState, world.getBlockEntity(pos) != null ? world.getBlockEntity(pos) : null, Sources.FIRE);
            }
        } catch (Throwable t) {
            Guard.report("FireBlockMixin", t);
        }
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"
            )
    )
    private boolean ledgerLogFireSpread(ServerLevel world, BlockPos targetPos, BlockState fireState, int flags, Operation<Boolean> original, @Local(argsOnly = true) BlockPos pos) {
        boolean spread = false;
        try {
            spread = !targetPos.equals(pos) && world.getBlockState(targetPos).isAir();
        } catch (Throwable t) {
            Guard.report("FireBlockMixin", t);
        }
        boolean result = original.call(world, targetPos, fireState, flags);
        if (result && spread) {
            try {
                if (LoggingContext.fireSpread()) {
                    BlockPlaceCallback.EVENT.invoker().place(world, targetPos.immutable(), world.getBlockState(targetPos), null, Sources.FIRE);
                }
            } catch (Throwable t) {
                Guard.report("FireBlockMixin", t);
            }
        }
        return result;
    }
}
