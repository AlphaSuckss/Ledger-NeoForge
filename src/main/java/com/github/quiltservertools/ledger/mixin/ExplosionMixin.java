package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.callbacks.BlockPlaceCallback;
import com.github.quiltservertools.ledger.utility.ExplosionAttribution;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Explosion.class)
public abstract class ExplosionMixin {
    @WrapOperation(
        method = "finalizeExplosion",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"
        )
    )
    private boolean ledgerExplosionFireCallback(Level world, BlockPos blockPos, BlockState blockState, Operation<Boolean> original) {
        try {
            Explosion explosion = (Explosion) (Object) this;

            BlockPlaceCallback.EVENT.invoker().place(
                world,
                blockPos,
                blockState,
                world.getBlockEntity(blockPos),
                ExplosionAttribution.source(explosion),
                ExplosionAttribution.player(explosion)
            );
        } catch (Throwable t) {
            Guard.report("ExplosionMixin", t);
        }
        return original.call(world, blockPos, blockState);
    }

    @WrapOperation(
        method = "finalizeExplosion",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;onBlockExploded(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/Explosion;)V",
            remap = false
        )
    )
    private void ledgerBlockExplodeCallback(BlockState blockState, Level world, BlockPos blockPos, Explosion explosion, Operation<Void> original) {
        try {
            BlockBreakCallback.EVENT.invoker().breakBlock(
                world,
                blockPos,
                blockState,
                world.getBlockEntity(blockPos),
                ExplosionAttribution.source(explosion),
                ExplosionAttribution.player(explosion)
            );
        } catch (Throwable t) {
            Guard.report("ExplosionMixin", t);
        }
        original.call(blockState, world, blockPos, explosion);
    }
}
