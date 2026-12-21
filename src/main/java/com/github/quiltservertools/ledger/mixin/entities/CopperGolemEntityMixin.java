package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.BlockPlaceCallback;
import com.github.quiltservertools.ledger.callbacks.EntityModifyCallback;
import com.github.quiltservertools.ledger.listeners.EntityCallbackListenerKt;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.NbtUtilsKt;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CopperGolem.class)
public abstract class CopperGolemEntityMixin {
    @Inject(method = "mobInteract", at = @At("HEAD"))
    private void ledger$snapshot(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir, @Share("ledgerOldTags") LocalRef<CompoundTag> oldTags) {
        oldTags.set(null);
        try {
            CopperGolem golem = (CopperGolem) (Object) this;
            if (!golem.level().isClientSide()) {
                oldTags.set(NbtUtilsKt.saveTag(golem));
            }
        } catch (Throwable t) {
            Guard.report("CopperGolemEntityMixin", t);
        }
    }

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/golem/CopperGolem;shear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/sounds/SoundSource;Lnet/minecraft/world/item/ItemStack;)V", shift = At.Shift.AFTER), require = 0)
    private void ledger$logShear(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir, @Share("ledgerOldTags") LocalRef<CompoundTag> oldTags) {
        try {
            ledger$log(player, hand, oldTags.get(), Sources.SHEAR);
        } catch (Throwable t) {
            Guard.report("CopperGolemEntityMixin", t);
        }
    }

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/golem/CopperGolem;usePlayerItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"))
    private void ledger$logWax(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir, @Share("ledgerOldTags") LocalRef<CompoundTag> oldTags) {
        try {
            ledger$log(player, hand, oldTags.get(), Sources.WAX);
        } catch (Throwable t) {
            Guard.report("CopperGolemEntityMixin", t);
        }
    }

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private void ledger$logScrape(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir, @Share("ledgerOldTags") LocalRef<CompoundTag> oldTags) {
        try {
            ledger$log(player, hand, oldTags.get(), Sources.INTERACT);
        } catch (Throwable t) {
            Guard.report("CopperGolemEntityMixin", t);
        }
    }

    @Unique
    private void ledger$log(Player player, InteractionHand hand, CompoundTag oldTags, String source) {
        if (oldTags == null) {
            return;
        }
        CopperGolem golem = (CopperGolem) (Object) this;
        EntityModifyCallback.EVENT.invoker().modify(golem.level(), golem.blockPosition(), oldTags, golem, player.getItemInHand(hand).copy(), player, source);
    }

    @Inject(method = "turnToStatue", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/golem/CopperGolem;discard()V"))
    private void ledger$logStatue(ServerLevel level, CallbackInfo ci) {
        try {
            CopperGolem golem = (CopperGolem) (Object) this;
            BlockPos pos = golem.blockPosition();
            EntityCallbackListenerKt.onEntityRemoved(level, pos, golem, Sources.STATUE);
            BlockPlaceCallback.EVENT.invoker().place(level, pos, level.getBlockState(pos), level.getBlockEntity(pos), Sources.STATUE);
        } catch (Throwable t) {
            Guard.report("CopperGolemEntityMixin", t);
        }
    }
}
