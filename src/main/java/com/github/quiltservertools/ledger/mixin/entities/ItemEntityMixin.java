package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.ItemPickUpCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Inject(method = "playerTouch", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"))
    private void storeEntity(Player player, CallbackInfo ci, @Share("ledgerOriginalStack") LocalRef<ItemStack> original) {
        original.set(null);
        try {
            original.set(((ItemEntity) (Object) this).getItem().copy());
        } catch (Throwable t) {
            Guard.report("ItemEntityMixin", t);
        }
    }

    @Inject(method = "playerTouch", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;take(Lnet/minecraft/world/entity/Entity;I)V"))
    private void logPlayerItemPickUp(Player player, CallbackInfo ci, @Share("ledgerOriginalStack") LocalRef<ItemStack> original) {
        try {
            ItemStack before = original.get();
            if (before == null || before.isEmpty()) {
                return;
            }
            ItemEntity self = (ItemEntity) (Object) this;
            int taken = before.getCount() - self.getItem().getCount();
            if (taken <= 0) {
                return;
            }
            ItemEntity snapshot = new ItemEntity(self.level(), self.getX(), self.getY(), self.getZ(), before.copyWithCount(taken));
            ItemPickUpCallback.EVENT.invoker().pickUp(snapshot, player);
        } catch (Throwable t) {
            Guard.report("ItemEntityMixin", t);
        }
    }
}
