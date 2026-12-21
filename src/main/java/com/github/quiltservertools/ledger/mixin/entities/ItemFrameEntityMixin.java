package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.utility.NbtUtilsKt;
import net.minecraft.server.level.ServerLevel;
import com.github.quiltservertools.ledger.callbacks.EntityKillCallback;
import com.github.quiltservertools.ledger.callbacks.EntityModifyCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemFrame.class)
public abstract class ItemFrameEntityMixin {
    @Shadow
    public abstract ItemStack getItem();

    @Unique
    private CompoundTag oldEntityTags;

    @Inject(method = "interact", at = @At(value = "HEAD"))
    private void ledgerLogOldEntity(Player player, InteractionHand hand, Vec3 location, CallbackInfoReturnable<InteractionResult> cir) {
        Entity entity = (Entity) (Object) this;
        oldEntityTags = null;
        try {
            oldEntityTags = NbtUtilsKt.saveTag(entity);
        } catch (Throwable t) {
            Guard.report("ItemFrameEntityMixin", t);
        }
    }

    @Inject(method = "dropItem(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Z)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/ItemFrame;setItem(Lnet/minecraft/world/item/ItemStack;)V"))
    private void ledgerLogOldEntity2(ServerLevel level, @Nullable Entity entityActor, boolean alwaysDrop, CallbackInfo ci) {
        if (entityActor == null) {
            return;
        }
        Entity entity = (Entity) (Object) this;
        oldEntityTags = null;
        try {
            oldEntityTags = NbtUtilsKt.saveTag(entity);
        } catch (Throwable t) {
            Guard.report("ItemFrameEntityMixin", t);
        }
    }

    @Inject(method = "interact", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/ItemFrame;setItem(Lnet/minecraft/world/item/ItemStack;)V", shift = At.Shift.AFTER))
    private void ledgerItemFrameEquip(Player player, InteractionHand hand, Vec3 location, CallbackInfoReturnable<InteractionResult> cir) {
        if (oldEntityTags == null) {
            return;
        }
        ItemStack playerStack = player.getItemInHand(hand);
        Entity entity = (Entity) (Object) this;
        EntityModifyCallback.EVENT.invoker().modify(player.level(), entity.blockPosition(), oldEntityTags, entity, playerStack, player, Sources.EQUIP);
    }

    @Inject(method = "dropItem(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Z)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/ItemFrame;setItem(Lnet/minecraft/world/item/ItemStack;)V"))
    private void ledgerItemFrameRemove(ServerLevel level, @Nullable Entity entityActor, boolean alwaysDrop, CallbackInfo ci) {
        if (oldEntityTags == null) {
            return;
        }
        ItemStack entityStack = this.getItem();
        if (entityStack.isEmpty() || entityActor == null) {
            return;
        }
        Entity entity = (Entity) (Object) this;
        EntityModifyCallback.EVENT.invoker().modify(entityActor.level(), entity.blockPosition(), oldEntityTags, entity, entityStack, entityActor, Sources.REMOVE);
    }

    @Inject(method = "interact", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/ItemFrame;setRotation(I)V", shift = At.Shift.AFTER))
    private void ledgerItemFrameRotate(Player player, InteractionHand hand, Vec3 location, CallbackInfoReturnable<InteractionResult> cir) {
        if (oldEntityTags == null) {
            return;
        }
        Entity entity = (Entity) (Object) this;
        EntityModifyCallback.EVENT.invoker().modify(player.level(), entity.blockPosition(), oldEntityTags, entity, null, player, Sources.ROTATE);
    }

    @Inject(method = "hurtServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/HangingEntity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private void ledgerItemFrameKill(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        Entity entity = (Entity) (Object) this;
        EntityKillCallback.EVENT.invoker().kill(entity.level(), entity.blockPosition(), entity, source);
    }

    @Inject(method = "survives", at = @At(value = "RETURN"))
    private void ledgerItemFrameKill(CallbackInfoReturnable<Boolean> cir) {
        Entity entity = (Entity) (Object) this;
        if (cir.getReturnValue() == Boolean.FALSE && !entity.level().isClientSide() && !entity.isRemoved() && entity.level().getEntity(entity.getId()) == entity) {
            EntityKillCallback.EVENT.invoker().kill(entity.level(), entity.blockPosition(), entity, entity.damageSources().magic());
        }
    }
}
