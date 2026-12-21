package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.ItemDropCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerEntityMixin {
    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/util/Prediction;)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("RETURN"))
    private void logPlayerItemDrop(ItemStack stack, boolean dropAround, Prediction prediction, CallbackInfoReturnable<ItemEntity> cir) {
        try {
            ItemEntity itemEntity = cir.getReturnValue();
            if (itemEntity != null) {
                ItemDropCallback.EVENT.invoker().drop(itemEntity, (ServerPlayer) (Object) this);
            }
        } catch (Throwable t) {
            Guard.report("ServerPlayerEntityMixin", t);
        }
    }
}
