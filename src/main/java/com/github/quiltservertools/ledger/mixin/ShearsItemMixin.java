package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.EntityModifyCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.NbtUtilsKt;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ShearsItem.class)
public abstract class ShearsItemMixin {
    @Inject(method = "interactLivingEntity", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/common/IForgeShearable;onSheared(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;I)Ljava/util/List;"), require = 0)
    private void ledgerSnapshotShear(ItemStack stack, Player player, LivingEntity entity, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir, @Share("ledgerOldTags") LocalRef<CompoundTag> oldTags) {
        oldTags.set(null);
        try {
            if (!entity.level().isClientSide() && (entity instanceof Sheep || entity instanceof SnowGolem || entity instanceof CopperGolem)) {
                oldTags.set(NbtUtilsKt.saveTag(entity));
            }
        } catch (Throwable t) {
            Guard.report("ShearsItemMixin", t);
        }
    }

    @Inject(method = "interactLivingEntity", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/common/IForgeShearable;onSheared(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;I)Ljava/util/List;", shift = At.Shift.AFTER), require = 0)
    private void ledgerLogShear(ItemStack stack, Player player, LivingEntity entity, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir, @Share("ledgerOldTags") LocalRef<CompoundTag> oldTags) {
        try {
            CompoundTag old = oldTags.get();
            if (old != null) {
                EntityModifyCallback.EVENT.invoker().modify(player.level(), entity.blockPosition(), old, entity, null, player, Sources.SHEAR);
            }
        } catch (Throwable t) {
            Guard.report("ShearsItemMixin", t);
        }
    }
}
