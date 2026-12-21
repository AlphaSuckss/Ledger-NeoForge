package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.BlockPlaceCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightningBolt.class)
public abstract class LightningEntityMixin {
    @Inject(method = "spawnFire", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z", shift = At.Shift.AFTER, ordinal = 0))
    private void logFirePlacedByLightningBolt(int spreadAttempts, CallbackInfo ci, @Local(ordinal = 0) BlockPos blockPos, @Local BlockState blockState) {
        try {
            LightningBolt entity = (LightningBolt) (Object) this;
            BlockPlaceCallback.EVENT.invoker().place(entity.getCommandSenderWorld(), blockPos, blockState, null, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath());
        } catch (Throwable t) {
            Guard.report("LightningEntityMixin", t);
        }
    }

    @Inject(method = "spawnFire", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z", shift = At.Shift.AFTER, ordinal = 1))
    private void logFirePlacedByLightningBolt(int spreadAttempts, CallbackInfo ci, @Local(ordinal = 0) BlockPos blockPos, @Local BlockState blockState, @Local(ordinal = 1) BlockPos blockPos2) {
        try {
            LightningBolt entity = (LightningBolt) (Object) this;
            BlockPlaceCallback.EVENT.invoker().place(entity.getCommandSenderWorld(), blockPos2, blockState, null, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath());
        } catch (Throwable t) {
            Guard.report("LightningEntityMixin", t);
        }
    }
}
