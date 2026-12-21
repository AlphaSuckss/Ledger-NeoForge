package com.github.quiltservertools.ledger.mixin.platform;

import com.github.quiltservertools.ledger.platform.PlayerBlockBreakCallback;
import com.github.quiltservertools.ledger.utility.BlockContents;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.github.quiltservertools.ledger.utility.MultiBlockLogging;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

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
                    target = "Lnet/minecraft/server/level/ServerPlayerGameMode;removeBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;ZLnet/minecraft/world/item/ItemStack;)Z"
            )
    )
    private boolean ledger$afterBlockBreak(
            ServerPlayerGameMode instance,
            BlockPos pos,
            BlockState state,
            boolean canHarvest,
            ItemStack toolStack,
            Operation<Boolean> original,
            @Local(ordinal = 0) BlockState originalState,
            @Local BlockEntity blockEntity
    ) {
        BlockEntity snapshot = blockEntity;
        LoggingContext.setBreaker(player);
        try {
            snapshot = BlockContents.snapshot(level, blockEntity);
            LoggingContext.setBrokenPart(LoggingContext.multiBlocks() ? MultiBlockLogging.otherPartPos(originalState, pos) : null);
        } catch (Throwable t) {
            Guard.report("ServerPlayerGameModeMixin", t);
        }
        boolean removed;
        try {
            removed = original.call(instance, pos, state, canHarvest, toolStack);
        } finally {
            LoggingContext.setBreaker(null);
            LoggingContext.setBrokenPart(null);
        }
        if (removed) {
            try {
                PlayerBlockBreakCallback.AFTER.invoker().afterBlockBreak(level, player, pos, originalState, snapshot);
                MultiBlockLogging.logBrokenPart(level, pos, originalState, Sources.PLAYER, player);
            } catch (Throwable t) {
                Guard.report("ServerPlayerGameModeMixin", t);
            }
        }
        return removed;
    }
}
