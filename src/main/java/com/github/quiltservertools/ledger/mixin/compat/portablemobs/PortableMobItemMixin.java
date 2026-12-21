package com.github.quiltservertools.ledger.mixin.compat.portablemobs;

import com.github.quiltservertools.ledger.compat.portablemobs.PortableMobsCompat;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.dremoline.portablemobs.PortableMobItem")
public abstract class PortableMobItemMixin {
    @Inject(
            method = "interactWithEntity",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;remove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V"
            ),
            require = 0
    )
    private void ledger$logCapture(
            ItemStack stack,
            LivingEntity target,
            Player player,
            InteractionHand hand,
            CallbackInfoReturnable<?> cir
    ) {
        try {
            PortableMobsCompat.onCaptured(player, target);
        } catch (Throwable t) {
            Guard.report("PortableMobItemMixin", t);
        }
    }

    @WrapOperation(
            method = "interactWithBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"
            ),
            require = 0
    )
    private boolean ledger$logRelease(
            Level level,
            Entity entity,
            Operation<Boolean> original,
            @Local(argsOnly = true) Player player
    ) {
        boolean added = original.call(level, entity);
        if (added) {
            try {
                PortableMobsCompat.onReleased(player, entity);
            } catch (Throwable t) {
                Guard.report("PortableMobItemMixin", t);
            }
        }
        return added;
    }
}
