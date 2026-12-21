package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockPlaceCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.fluids.FluidInteractionRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FluidInteractionRegistry.class, remap = false)
public abstract class FluidBlockMixin {
    @WrapOperation(
            method = "canInteract",
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/fluids/FluidInteractionRegistry$FluidInteraction;interact(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/FluidState;)V")
    )
    private static void ledgerLogFluidBlockForm(FluidInteractionRegistry.FluidInteraction instance, Level world, BlockPos blockPos, BlockPos relativePos, FluidState fluidState, Operation<Void> original) {
        original.call(instance, world, blockPos, relativePos, fluidState);
        try {
            if (!LoggingContext.fluidSolidify()) return;

            BlockPlaceCallback.EVENT.invoker().place(
                    world,
                    blockPos,
                    world.getBlockState(blockPos),
                    null,
                    Sources.FLUID
            );
        } catch (Throwable t) {
            Guard.report("FluidBlockMixin", t);
        }
    }
}
