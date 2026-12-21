package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockPlaceCallback;
import com.github.quiltservertools.ledger.utility.ExplosionAttribution;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {
    @Shadow
    @Final
    private ServerLevel level;

    @Inject(
        method = "createFire",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"
        )
    )
    private void ledgerExplosionFireCallback(List<BlockPos> blocks, CallbackInfo ci, @Local BlockPos blockPos) {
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
            Guard.report("ServerExplosionMixin", t);
        }
    }
}
