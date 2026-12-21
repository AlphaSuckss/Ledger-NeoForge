package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.ItemPickUpCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Unique
    private ItemEntity itemEntity;

    @Inject(method = "playerTouch", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"))
    private void storeEntity(Player player, CallbackInfo ci) {
        itemEntity = null;
        try {
            itemEntity = ((ItemEntity) (Object) this).copy();
        } catch (Throwable t) {
            Guard.report("ItemEntityMixin", t);
        }
    }

    @Inject(method = "playerTouch", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;take(Lnet/minecraft/world/entity/Entity;I)V"))
    private void logPlayerItemPickUp(Player player, CallbackInfo ci) {
        if (itemEntity != null) {
            ItemPickUpCallback.EVENT.invoker().pickUp(itemEntity, player);
        }
    }
}
