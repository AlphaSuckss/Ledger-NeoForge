package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.MobGriefing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Fox.FoxEatBerriesGoal.class)
public abstract class FoxEatBerriesGoalMixin extends MoveToBlockGoal {
    public FoxEatBerriesGoalMixin(PathfinderMob mob, double speedModifier, int searchRange) {
        super(mob, speedModifier, searchRange);
    }

    @Unique
    private void ledgerLogBerryChange(Level level, BlockPos pos, BlockState oldState) {
        try {
            BlockState newState = level.getBlockState(pos);
            if (MobGriefing.enabled() && newState != oldState) {
                BlockChangeCallback.EVENT.invoker().changeBlock(level, pos, oldState, newState, null, null, MobGriefing.source(this.mob));
            }
        } catch (Throwable t) {
            Guard.report("FoxEatBerriesGoalMixin", t);
        }
    }

    @WrapOperation(method = "pickSweetBerries", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean ledgerLogFoxSweetBerries(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        BlockState oldState = level.getBlockState(pos);
        boolean result = original.call(level, pos, state, flags);
        ledgerLogBerryChange(level, pos, oldState);
        return result;
    }

    @WrapOperation(method = "pickGlowBerry", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/CaveVines;use(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult ledgerLogFoxGlowBerries(Entity entity, BlockState state, Level level, BlockPos pos, Operation<InteractionResult> original) {
        BlockState oldState = level.getBlockState(pos);
        InteractionResult result = original.call(entity, state, level, pos);
        ledgerLogBerryChange(level, pos, oldState);
        return result;
    }
}
