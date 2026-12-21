package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.BlockPlaceCallback;
import com.github.quiltservertools.ledger.callbacks.EntityModifyCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.NbtUtilsKt;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SnowGolem.class)
public abstract class SnowGolemEntityMixin {
    @Inject(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z", shift = At.Shift.AFTER))
    public void logSnowGolemSnow(CallbackInfo ci, @Local BlockState blockState, @Local BlockPos blockPos) {
        BlockPlaceCallback.EVENT.invoker().place(((LivingEntity) (Object) this).level(), blockPos, blockState, null, Sources.SNOW_GOLEM);
    }

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/golem/SnowGolem;shear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/sounds/SoundSource;Lnet/minecraft/world/item/ItemStack;)V"), require = 0)
    private void ledgerSnapshotShear(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir, @Share("ledgerOldTags") LocalRef<CompoundTag> oldTags) {
        try {
            oldTags.set(NbtUtilsKt.saveTag((SnowGolem) (Object) this));
        } catch (Throwable t) {
            oldTags.set(null);
            Guard.report("SnowGolemEntityMixin", t);
        }
    }

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/golem/SnowGolem;shear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/sounds/SoundSource;Lnet/minecraft/world/item/ItemStack;)V", shift = At.Shift.AFTER), require = 0)
    private void ledgerLogShear(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir, @Share("ledgerOldTags") LocalRef<CompoundTag> oldTags) {
        SnowGolem golem = (SnowGolem) (Object) this;
        if (oldTags.get() != null) {
            EntityModifyCallback.EVENT.invoker().modify(player.level(), golem.blockPosition(), oldTags.get(), golem, null, player, Sources.SHEAR);
        }
    }
}
