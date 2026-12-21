package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.level.block.state.pattern.BlockPattern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(CarvedPumpkinBlock.class)
public abstract class CarvedPumpkinBlockMixin {
    @Inject(method = "clearPatternBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", shift = At.Shift.AFTER), locals = LocalCapture.CAPTURE_FAILEXCEPTION)
    private static void logStatueBreak(Level world, BlockPattern.BlockPatternMatch patternResult, CallbackInfo ci, int i, int j, BlockInWorld cachedBlockPosition) {
        try {
            if (cachedBlockPosition.getState().isAir()) {
                return;
            }
            BlockBreakCallback.EVENT.invoker().breakBlock(world, cachedBlockPosition.getPos(), cachedBlockPosition.getState(), cachedBlockPosition.getEntity(), Sources.STATUE);
        } catch (Throwable t) {
            Guard.report("CarvedPumpkinBlockMixin", t);
        }
    }
}
