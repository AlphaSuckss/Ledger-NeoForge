package com.github.quiltservertools.ledger.mixin.compat.create;

import com.github.quiltservertools.ledger.compat.create.CreateCompat;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.deployer.DeployerHandler", remap = false)
public abstract class DeployerHandlerMixin {
    @Inject(method = "tryHarvestBlock", at = @At("HEAD"), require = 0)
    private static void ledger$snapshotHarvested(
            ServerPlayer player,
            ServerPlayerGameMode gameMode,
            BlockPos pos,
            CallbackInfoReturnable<Boolean> cir,
            @Share("ledgerHarvested") LocalRef<Object> snapshot
    ) {
        snapshot.set(CreateCompat.snapshot(player.serverLevel(), pos));
    }

    @Inject(method = "tryHarvestBlock", at = @At("RETURN"), require = 0)
    private static void ledger$logHarvested(
            ServerPlayer player,
            ServerPlayerGameMode gameMode,
            BlockPos pos,
            CallbackInfoReturnable<Boolean> cir,
            @Share("ledgerHarvested") LocalRef<Object> snapshot
    ) {
        CreateCompat.onDestroyed(player.serverLevel(), snapshot.get(), player);
    }
}
