package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FlowerPotBlock.class)
public abstract class FlowerPotBlockMixin {
    @WrapOperation(method = "useWithoutItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    public boolean logFlowerPotInteractions(Level instance, BlockPos setPos, BlockState state, int flags, Operation<Boolean> original, BlockState oldState, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        try {
            BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, oldState, state, null, null, player);
        } catch (Throwable t) {
            Guard.report("FlowerPotBlockMixin", t);
        }
        return original.call(instance, setPos, state, flags);
    }

    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    public boolean logFlowerPotPlanting(Level instance, BlockPos setPos, BlockState state, int flags, Operation<Boolean> original, ItemStack stack, BlockState oldState, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        try {
            BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, world.getBlockState(pos), state, null, null, player);
        } catch (Throwable t) {
            Guard.report("FlowerPotBlockMixin", t);
        }
        return original.call(instance, setPos, state, flags);
    }
}
