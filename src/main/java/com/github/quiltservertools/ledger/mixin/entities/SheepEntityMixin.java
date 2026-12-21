package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.EntityModifyCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.NbtUtilsKt;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Sheep.class)
public abstract class SheepEntityMixin {
    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/sheep/Sheep;shear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/sounds/SoundSource;Lnet/minecraft/world/item/ItemStack;)V"), require = 0)
    private void ledgerSnapshotShear(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir, @Share("ledgerOldTags") LocalRef<CompoundTag> oldTags) {
        oldTags.set(null);
        try {
            oldTags.set(NbtUtilsKt.saveTag((Sheep) (Object) this));
        } catch (Throwable t) {
            Guard.report("SheepEntityMixin", t);
        }
    }

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/sheep/Sheep;shear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/sounds/SoundSource;Lnet/minecraft/world/item/ItemStack;)V", shift = At.Shift.AFTER), require = 0)
    private void ledgerLogShear(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir, @Share("ledgerOldTags") LocalRef<CompoundTag> oldTags) {
        try {
            Sheep sheep = (Sheep) (Object) this;
            if (oldTags.get() != null) {
                EntityModifyCallback.EVENT.invoker().modify(player.level(), sheep.blockPosition(), oldTags.get(), sheep, null, player, Sources.SHEAR);
            }
        } catch (Throwable t) {
            Guard.report("SheepEntityMixin", t);
        }
    }
}
