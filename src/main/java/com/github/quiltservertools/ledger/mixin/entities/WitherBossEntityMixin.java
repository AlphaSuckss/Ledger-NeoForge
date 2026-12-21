package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.utility.BlockContents;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.MobGriefing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WitherBoss.class)
public abstract class WitherBossEntityMixin {
    @WrapOperation(method = "customServerAiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"))
    private boolean ledgerLogWitherBreakingBlocks(ServerLevel level, BlockPos pos, boolean dropBlock, Entity breaker, Operation<Boolean> original) {
        BlockState oldState = level.getBlockState(pos);
        BlockEntity oldBlockEntity = null;
        try {
            oldBlockEntity = BlockContents.snapshot(level, level.getBlockEntity(pos));
        } catch (Throwable t) {
            Guard.report("WitherBossEntityMixin", t);
        }
        boolean result = original.call(level, pos, dropBlock, breaker);
        try {
            if (result && MobGriefing.enabled()) {
                BlockBreakCallback.EVENT.invoker().breakBlock(level, pos, oldState, oldBlockEntity, MobGriefing.source((WitherBoss) (Object) this));
            }
        } catch (Throwable t) {
            Guard.report("WitherBossEntityMixin", t);
        }
        return result;
    }
}
