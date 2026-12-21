package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.MobGriefing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.entity.animal.rabbit.Rabbit$RaidGardenGoal")
public abstract class RabbitRaidGardenGoalMixin extends MoveToBlockGoal {
    public RabbitRaidGardenGoalMixin(PathfinderMob mob, double speedModifier, int searchRange) {
        super(mob, speedModifier, searchRange);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean ledgerLogRabbitEatCarrot(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        BlockState oldState = level.getBlockState(pos);
        boolean result = original.call(level, pos, state, flags);
        try {
            if (result && MobGriefing.enabled()) {
                String source = MobGriefing.source(this.mob);
                if (state.isAir()) {
                    BlockBreakCallback.EVENT.invoker().breakBlock(level, pos, oldState, null, source);
                } else {
                    BlockChangeCallback.EVENT.invoker().changeBlock(level, pos, oldState, state, null, null, source);
                }
            }
        } catch (Throwable t) {
            Guard.report("RabbitRaidGardenGoalMixin", t);
        }
        return result;
    }
}
