package com.github.quiltservertools.ledger.mixin.compat.carryon;

import com.github.quiltservertools.ledger.compat.carryon.CarryOnCompat;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.BiFunction;
import java.util.function.Function;

@Pseudo
@Mixin(targets = "tschipp.carryon.common.carry.PickupHandler", remap = false)
public abstract class PickupHandlerMixin {
    @Inject(method = "tryPickUpBlock", at = @At("HEAD"), require = 0)
    private static void ledger$snapshotBlock(
            ServerPlayer player,
            BlockPos pos,
            Level level,
            BiFunction<BlockState, BlockPos, Boolean> callback,
            CallbackInfoReturnable<Boolean> cir,
            @Share("ledgerBlock") LocalRef<Object> snapshot
    ) {
        try {
            snapshot.set(CarryOnCompat.snapshotBlock(level, pos));
        } catch (Throwable t) {
            Guard.report("PickupHandlerMixin", t);
        }
    }

    @Inject(method = "tryPickUpBlock", at = @At("RETURN"), require = 0)
    private static void ledger$logBlockPickup(
            ServerPlayer player,
            BlockPos pos,
            Level level,
            BiFunction<BlockState, BlockPos, Boolean> callback,
            CallbackInfoReturnable<Boolean> cir,
            @Share("ledgerBlock") LocalRef<Object> snapshot
    ) {
        try {
            if (cir.getReturnValueZ()) {
                CarryOnCompat.onBlockPickedUp(player, level, pos, snapshot.get());
            }
        } catch (Throwable t) {
            Guard.report("PickupHandlerMixin", t);
        }
    }

    @Inject(method = "tryPickupEntity", at = @At("HEAD"), require = 0)
    private static void ledger$snapshotEntity(
            ServerPlayer player,
            Entity entity,
            Function<Entity, Boolean> callback,
            CallbackInfoReturnable<Boolean> cir,
            @Share("ledgerEntity") LocalRef<Object> snapshot
    ) {
        try {
            snapshot.set(CarryOnCompat.snapshotEntity(entity));
        } catch (Throwable t) {
            Guard.report("PickupHandlerMixin", t);
        }
    }

    @Inject(method = "tryPickupEntity", at = @At("RETURN"), require = 0)
    private static void ledger$logEntityPickup(
            ServerPlayer player,
            Entity entity,
            Function<Entity, Boolean> callback,
            CallbackInfoReturnable<Boolean> cir,
            @Share("ledgerEntity") LocalRef<Object> snapshot
    ) {
        try {
            if (cir.getReturnValueZ()) {
                CarryOnCompat.onEntityPickedUp(player, snapshot.get());
            }
        } catch (Throwable t) {
            Guard.report("PickupHandlerMixin", t);
        }
    }
}
