package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.ItemInsertCallback;
import com.github.quiltservertools.ledger.callbacks.ItemRemoveCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TransportItemsBetweenContainers.class)
public abstract class MoveItemsTaskMixin {
    @Shadow
    private TransportItemsBetweenContainers.TransportItemTarget target;

    @Inject(method = "pickUpItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/Container;setChanged()V"))
    private void ledger$logTake(PathfinderMob mob, Container container, CallbackInfo ci) {
        try {
            ItemStack taken = mob.getMainHandItem();
            if (target == null || taken.isEmpty() || !(mob.level() instanceof ServerLevel level)) {
                return;
            }
            ItemRemoveCallback.EVENT.invoker().remove(taken.copy(), target.pos(), level, BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath(), null);
        } catch (Throwable t) {
            Guard.report("MoveItemsTaskMixin", t);
        }
    }

    @Inject(method = "putDownItem", at = @At("HEAD"))
    private void ledger$snapshotHeld(PathfinderMob mob, Container container, CallbackInfo ci, @Share("ledgerHeld") LocalRef<ItemStack> held) {
        held.set(null);
        try {
            held.set(mob.getMainHandItem().copy());
        } catch (Throwable t) {
            Guard.report("MoveItemsTaskMixin", t);
        }
    }

    @Inject(method = "putDownItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/Container;setChanged()V"))
    private void ledger$logPlace(PathfinderMob mob, Container container, CallbackInfo ci, @Local ItemStack remaining, @Share("ledgerHeld") LocalRef<ItemStack> held) {
        try {
            ItemStack before = held.get();
            if (target == null || before == null || before.isEmpty() || !(mob.level() instanceof ServerLevel level)) {
                return;
            }
            int placed = before.getCount() - (remaining.isEmpty() ? 0 : remaining.getCount());
            if (placed > 0) {
                ItemInsertCallback.EVENT.invoker().insert(before.copyWithCount(placed), target.pos(), level, BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath(), null);
            }
        } catch (Throwable t) {
            Guard.report("MoveItemsTaskMixin", t);
        }
    }
}
