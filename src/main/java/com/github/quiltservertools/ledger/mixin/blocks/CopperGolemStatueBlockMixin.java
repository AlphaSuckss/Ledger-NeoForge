package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CopperGolemStatueBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CopperGolemStatueBlock.class)
public abstract class CopperGolemStatueBlockMixin {
    @WrapOperation(method = "updatePose", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean ledger$logPoseChange(Level instance, BlockPos blockPos, BlockState newState, int flags, Operation<Boolean> original, Level level, BlockState oldState, BlockPos pos, Player player) {
        BlockEntity blockEntity = null;
        try {
            blockEntity = instance.getBlockEntity(blockPos);
        } catch (Throwable t) {
            Guard.report("CopperGolemStatueBlockMixin", t);
        }
        boolean changed = original.call(instance, blockPos, newState, flags);
        if (changed && !instance.isClientSide()) {
            try {
                BlockChangeCallback.EVENT.invoker().changeBlock(instance, blockPos, oldState, newState, blockEntity, instance.getBlockEntity(blockPos), player != null ? Sources.PLAYER : Sources.INTERACT, player);
            } catch (Throwable t) {
                Guard.report("CopperGolemStatueBlockMixin", t);
            }
        }
        return changed;
    }
}
