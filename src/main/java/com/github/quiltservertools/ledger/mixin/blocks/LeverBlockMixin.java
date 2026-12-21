package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LeverBlock.class)
public abstract class LeverBlockMixin {

    @Unique
    private Player activePlayer;

    @WrapOperation(method = "use", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/LeverBlock;pull(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState ledger$trackPuller(LeverBlock lever, BlockState state, Level world, BlockPos pos, Operation<BlockState> original, BlockState useState, Level useWorld, BlockPos usePos, Player player, InteractionHand hand, BlockHitResult hit) {
        activePlayer = player;
        try {
            return original.call(lever, state, world, pos);
        } finally {
            activePlayer = null;
        }
    }

    @WrapOperation(method = "pull", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    public boolean logLeverUse(Level instance, BlockPos setPos, BlockState newState, int flags, Operation<Boolean> original, BlockState state, Level world, BlockPos pos) {
        try {
            Player player = activePlayer;
            if (player != null) {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, world.getBlockState(pos), newState, null, null, player);
            }
        } catch (Throwable t) {
            Guard.report("LeverBlockMixin", t);
        }

        return original.call(instance, setPos, newState, flags);
    }
}
