package com.github.quiltservertools.ledger.mixin.platform;

import com.github.quiltservertools.ledger.platform.PlayerBlockBreakCallback;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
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

/**
 * Fires {@link PlayerBlockBreakCallback#AFTER} once a player has really removed a block, as Fabric API's
 * PlayerBlockBreakEvents.AFTER did. NeoForge removes the block in its own {@code removeBlock} method, called once
 * for creative and once for survival.
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @Shadow
    protected ServerLevel level;

    @Shadow
    @Final
    protected ServerPlayer player;

    @WrapOperation(
            method = "destroyBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayerGameMode;removeBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Z"
            )
    )
    private boolean ledger$afterBlockBreak(
            ServerPlayerGameMode instance,
            BlockPos pos,
            BlockState state,
            boolean canHarvest,
            Operation<Boolean> original,
            @Local(ordinal = 0) BlockState originalState,
            @Local BlockEntity blockEntity
    ) {
        boolean removed = original.call(instance, pos, state, canHarvest);
        if (removed) {
            PlayerBlockBreakCallback.AFTER.invoker().afterBlockBreak(level, player, pos, originalState, blockEntity);
        }
        return removed;
    }
}
