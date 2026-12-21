package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.github.quiltservertools.ledger.utility.Sources;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FlowingFluid.class)
public abstract class FlowableFluidMixin {
    @Inject(method = "spreadTo", at = @At("HEAD"))
    private void ledgerLogFluidFlowBreak(LevelAccessor level, BlockPos pos, BlockState blockState, Direction direction, FluidState fluidState, CallbackInfo ci) {
        try {
            if (!(level instanceof Level world) || world.isClientSide()) return;
            if (blockState.isAir() || blockState.getBlock() instanceof LiquidBlock || blockState.getBlock() instanceof LiquidBlockContainer) return;
            if (!LoggingContext.fluidFlow()) return;

            String source = fluidState.is(FluidTags.LAVA) ? Sources.LAVA : fluidState.is(FluidTags.WATER) ? Sources.WATER : Sources.FLUID;
            BlockBreakCallback.EVENT.invoker().breakBlock(world, pos.immutable(), blockState, world.getBlockEntity(pos), source);
        } catch (Throwable t) {
            Guard.report("FlowableFluidMixin", t);
        }
    }
}
