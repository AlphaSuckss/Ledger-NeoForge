package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.utility.BlockContents;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.MobGriefing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.entity.monster.EnderMan$EndermanTakeBlockGoal")
public abstract class EndermanTakeBlockGoalMixin {
    @Shadow
    @Final
    private EnderMan enderman;

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean ledgerLogEndermanTake(Level level, BlockPos pos, boolean isMoving, Operation<Boolean> original) {
        BlockState oldState = level.getBlockState(pos);
        BlockEntity oldBlockEntity = null;
        try {
            oldBlockEntity = BlockContents.snapshot(level, level.getBlockEntity(pos));
        } catch (Throwable t) {
            Guard.report("EndermanTakeBlockGoalMixin", t);
        }
        boolean result = original.call(level, pos, isMoving);
        try {
            if (result && MobGriefing.enabled()) {
                BlockBreakCallback.EVENT.invoker().breakBlock(level, pos, oldState, oldBlockEntity, MobGriefing.source(enderman));
            }
        } catch (Throwable t) {
            Guard.report("EndermanTakeBlockGoalMixin", t);
        }
        return result;
    }
}
