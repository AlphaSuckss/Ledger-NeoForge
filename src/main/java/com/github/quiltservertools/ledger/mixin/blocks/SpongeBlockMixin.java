package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SpongeBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpongeBlock.class)
public abstract class SpongeBlockMixin {
    @Inject(method = "lambda$removeWaterBreadthFirstSearch$1", remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private static void logWaterDrainNonSource(BlockPos actorBlockPos, Level world, BlockState spongeState, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        try {
            BlockBreakCallback.EVENT.invoker().breakBlock(world, pos, world.getBlockState(pos), null, Sources.SPONGE);
        } catch (Throwable t) {
            Guard.report("SpongeBlockMixin", t);
        }
    }

    @Inject(method = "lambda$removeWaterBreadthFirstSearch$1", remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/block/BucketPickup;pickupBlock(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/item/ItemStack;"))
    private static void logWaterDrainSource(BlockPos actorBlockPos, Level world, BlockState spongeState, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        try {
            BlockBreakCallback.EVENT.invoker().breakBlock(world, pos, world.getBlockState(pos), null, Sources.SPONGE);
        } catch (Throwable t) {
            Guard.report("SpongeBlockMixin", t);
        }
    }

    @WrapOperation(method = "tryAbsorbWater", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean ledgerLogSpongeToWetSponge(Level world, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        BlockState oldBlockState = null;
        try {
            oldBlockState = world.getBlockState(pos);
        } catch (Throwable t) {
            Guard.report("SpongeBlockMixin", t);
        }
        boolean changed = original.call(world, pos, state, flags);
        if (changed && oldBlockState != null) {
            try {
                BlockState newBlockState = world.getBlockState(pos);
                if (oldBlockState != newBlockState) {
                    BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, oldBlockState, newBlockState, null, null, Sources.WET);
                }
            } catch (Throwable t) {
                Guard.report("SpongeBlockMixin", t);
            }
        }
        return changed;
    }
}
