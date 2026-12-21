package com.github.quiltservertools.ledger.mixin.platform;

import com.github.quiltservertools.ledger.platform.PlayerBlockBreakCallback;
import com.github.quiltservertools.ledger.utility.BlockContents;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.github.quiltservertools.ledger.utility.MultiBlockLogging;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @Shadow
    protected ServerLevel level;

    @Shadow
    @Final
    protected ServerPlayer player;

    @Inject(method = "destroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayerGameMode;removeBlock"))
    private void ledger$beforeBlockBreak(
            BlockPos pos,
            CallbackInfoReturnable<Boolean> cir,
            @Local(ordinal = 0) BlockState originalState,
            @Local BlockEntity blockEntity,
            @Share("ledgerSnapshot") LocalRef<BlockEntity> snapshot
    ) {
        snapshot.set(blockEntity);
        LoggingContext.setBreaker(player);
        try {
            snapshot.set(BlockContents.snapshot(level, blockEntity));
            LoggingContext.setBrokenPart(LoggingContext.multiBlocks() ? MultiBlockLogging.otherPartPos(originalState, pos) : null);
        } catch (Throwable t) {
            Guard.report("ServerPlayerGameModeMixin", t);
        }
    }

    @ModifyExpressionValue(method = "destroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayerGameMode;removeBlock"))
    private boolean ledger$afterBlockBreak(
            boolean removed,
            @Local(argsOnly = true) BlockPos pos,
            @Local(ordinal = 0) BlockState originalState,
            @Share("ledgerSnapshot") LocalRef<BlockEntity> snapshot
    ) {
        LoggingContext.setBreaker(null);
        LoggingContext.setBrokenPart(null);
        if (removed) {
            try {
                PlayerBlockBreakCallback.AFTER.invoker().afterBlockBreak(level, player, pos, originalState, snapshot.get());
                MultiBlockLogging.logBrokenPart(level, pos, originalState, Sources.PLAYER, player);
            } catch (Throwable t) {
                Guard.report("ServerPlayerGameModeMixin", t);
            }
        }
        return removed;
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void ledger$clearBreaker(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        LoggingContext.setBreaker(null);
        LoggingContext.setBrokenPart(null);
    }
}
