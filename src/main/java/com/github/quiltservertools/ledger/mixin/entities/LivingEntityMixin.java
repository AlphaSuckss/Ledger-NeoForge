package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.EntityKillCallback;
import com.github.quiltservertools.ledger.utility.DeathDrops;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @WrapMethod(method = "die")
    private void ledgerHoldKillUntilDrops(DamageSource source, Operation<Void> original) {
        LivingEntity entity = (LivingEntity) (Object) this;
        boolean holding = false;
        try {
            holding = DeathDrops.begin(entity);
        } catch (Throwable t) {
            Guard.report("LivingEntityMixin", t);
        }
        try {
            original.call(source);
        } finally {
            if (holding) {
                try {
                    DeathDrops.end(entity);
                } catch (Throwable t) {
                    Guard.report("LivingEntityMixin", t);
                }
            }
        }
    }

    @WrapMethod(method = "stopSleeping")
    private void ledger$trackSleeper(Operation<Void> original) {
        Player previous = LoggingContext.getSleeper();
        LoggingContext.setSleeper((Object) this instanceof Player player ? player : null);
        try {
            original.call();
        } finally {
            LoggingContext.setSleeper(previous);
        }
    }

    @Inject(
            method = "die",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/DamageSource;getEntity()Lnet/minecraft/world/entity/Entity;")
    )
    private void ledgerEntityKillInvoker(DamageSource source, CallbackInfo ci) {
        LivingEntity entity = (LivingEntity) (Object) this;

        EntityKillCallback.EVENT.invoker().kill(
                entity.level(), entity.blockPosition(), entity, source
        );
    }
}
