package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FarmlandBlock.class)
public abstract class FarmlandBlockMixin {

    @WrapOperation(method = "turnToBaseBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean logSetToBaseBlock(Level world, BlockPos pos, BlockState newState, Operation<Boolean> original, Entity entity, BlockState blockState, Level level, BlockPos blockPos) {
        boolean changed = original.call(world, pos, newState);
        if (!changed || world.isClientSide()) return changed;
        try {
            if (entity == null) {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, blockState, newState, null, null, Sources.DRY);
                return changed;
            }
            if (!LoggingContext.farmlandTrample()) return changed;
            Player player = entity instanceof Player entityPlayer ? entityPlayer : entity.getControllingPassenger() instanceof Player rider ? rider : null;
            if (player != null) {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, blockState, newState, null, null, Sources.TRAMPLE, player);
            } else {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, blockState, newState, null, null, Sources.TRAMPLE);
            }
        } catch (Throwable t) {
            Guard.report("FarmlandBlockMixin", t);
        }
        return changed;
    }
}
