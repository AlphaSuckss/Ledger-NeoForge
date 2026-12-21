package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DaylightDetectorBlock.class)
public abstract class DaylightDetectorBlockMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    public boolean logDaylightDetectorToggling(Level instance, BlockPos setPos, BlockState newState, int flags, Operation<Boolean> original, BlockState oldState, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        try {
            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (player == null) {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, oldState, newState, blockEntity, blockEntity, Sources.INTERACT);
            } else {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, oldState, newState, blockEntity, blockEntity, player);
            }
        } catch (Throwable t) {
            Guard.report("DaylightDetectorBlockMixin", t);
        }
        return original.call(instance, setPos, newState, flags);
    }
}
