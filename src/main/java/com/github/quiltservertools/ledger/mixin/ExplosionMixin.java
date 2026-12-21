package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockPlaceCallback;
import com.github.quiltservertools.ledger.utility.ExplosionAttribution;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.sugar.Local;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Explosion.class)
public abstract class ExplosionMixin {
    @Shadow
    @Final
    private Level level;

    @Inject(
        method = "finalizeExplosion",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"
        )
    )
    private void ledgerExplosionFireCallback(boolean particles, CallbackInfo ci,
                                             @Local ObjectListIterator<BlockPos> affectedBlocks, @Local BlockPos blockPos) {
        try {
            BlockState blockState = BaseFireBlock.getState(level, blockPos);
            Explosion explosion = (Explosion) (Object) this;

            BlockPlaceCallback.EVENT.invoker().place(
                level,
                blockPos,
                blockState,
                level.getBlockEntity(blockPos),
                ExplosionAttribution.source(explosion),
                ExplosionAttribution.player(explosion)
            );
        } catch (Throwable t) {
            Guard.report("ExplosionMixin", t);
        }
    }
}
