package com.github.quiltservertools.ledger.mixin.compat.create;

import com.github.quiltservertools.ledger.compat.create.CreateCompat;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.actors.harvester.HarvesterMovementBehaviour", remap = false)
public abstract class HarvesterMovementBehaviourMixin {
    @WrapOperation(
            method = "visitNewPosition",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z",
                    remap = true
            ),
            require = 0
    )
    private boolean ledger$logHarvest(Level level, BlockPos pos, BlockState state, Operation<Boolean> original) {
        BlockState before = level.getBlockState(pos);
        boolean changed = original.call(level, pos, state);
        if (changed) {
            try {
                CreateCompat.onReplanted(level, pos, before);
            } catch (Throwable t) {
                Guard.report("HarvesterMovementBehaviourMixin", t);
            }
        }
        return changed;
    }
}
