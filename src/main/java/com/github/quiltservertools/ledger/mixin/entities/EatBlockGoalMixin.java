package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.MobGriefing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EatBlockGoal.class)
public abstract class EatBlockGoalMixin {
    @Shadow
    @Final
    private Mob mob;

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean ledgerLogEatGrass(Level level, BlockPos pos, boolean dropBlock, Operation<Boolean> original) {
        BlockState oldState = level.getBlockState(pos);
        boolean result = original.call(level, pos, dropBlock);
        try {
            if (result && MobGriefing.enabled()) {
                BlockBreakCallback.EVENT.invoker().breakBlock(level, pos, oldState, null, MobGriefing.source(mob));
            }
        } catch (Throwable t) {
            Guard.report("EatBlockGoalMixin", t);
        }
        return result;
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean ledgerLogEatGrassBlock(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        BlockState oldState = level.getBlockState(pos);
        boolean result = original.call(level, pos, state, flags);
        try {
            if (result && MobGriefing.enabled()) {
                BlockChangeCallback.EVENT.invoker().changeBlock(level, pos, oldState, state, null, null, MobGriefing.source(mob));
            }
        } catch (Throwable t) {
            Guard.report("EatBlockGoalMixin", t);
        }
        return result;
    }
}
