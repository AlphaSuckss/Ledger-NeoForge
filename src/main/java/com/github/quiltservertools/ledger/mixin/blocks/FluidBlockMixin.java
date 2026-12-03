package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockPlaceCallback;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// NeoForge: LiquidBlock no longer forms obsidian/cobblestone/basalt itself (shouldSpreadLiquid is unused),
// the interactions run through FluidInteractionRegistry.canInteract instead
@Mixin(FluidInteractionRegistry.class)
public abstract class FluidBlockMixin {
    @WrapOperation(
            method = "canInteract",
            at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/fluids/FluidInteractionRegistry$FluidInteraction;interact(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/FluidState;)V")
    )
    private static void ledgerLogFluidBlockForm(FluidInteractionRegistry.FluidInteraction instance, Level world, BlockPos blockPos, BlockPos relativePos, FluidState fluidState, Operation<Void> original) {
        original.call(instance, world, blockPos, relativePos, fluidState);

        BlockPlaceCallback.EVENT.invoker().place(
                world,
                blockPos,
                world.getBlockState(blockPos),
                null,
                Sources.FLUID
        );
    }
}
