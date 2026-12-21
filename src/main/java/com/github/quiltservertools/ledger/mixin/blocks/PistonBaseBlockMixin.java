package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.github.quiltservertools.ledger.utility.PistonLogging;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PistonBaseBlock.class)
public abstract class PistonBaseBlockMixin {
    @Shadow
    @Final
    private boolean isSticky;

    @WrapOperation(
            method = "moveBlocks",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;resolve()Z"
            )
    )
    private boolean ledgerLogPistonMove(
            PistonStructureResolver resolver,
            Operation<Boolean> original,
            @Local(argsOnly = true) Level level,
            @Local(argsOnly = true) BlockPos pos,
            @Local(argsOnly = true) Direction facing,
            @Local(argsOnly = true) boolean extending
    ) {
        boolean result = original.call(resolver);
        if (result && !level.isClientSide()) {
            try {
                if (LoggingContext.pistons()) {
                    PistonLogging.logMove(level, pos, facing, extending, isSticky, resolver.getToPush(), resolver.getToDestroy());
                }
            } catch (Throwable t) {
                Guard.report("PistonBaseBlockMixin", t);
            }
        }
        return result;
    }
}
