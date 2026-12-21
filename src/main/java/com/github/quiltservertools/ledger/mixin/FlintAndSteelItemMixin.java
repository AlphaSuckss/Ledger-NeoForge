package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.callbacks.BlockPlaceCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FlintAndSteelItem.class)
public abstract class FlintAndSteelItemMixin {
    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    public boolean log(Level instance, BlockPos pos, BlockState state, int flags, Operation<Boolean> original, UseOnContext context) {
        try {
            var player = context.getPlayer();
            var world = context.getLevel();
            var oldState = world.getBlockState(pos);
            var be = world.getBlockEntity(pos);

            if (oldState.getBlock().equals(state.getBlock())) {
                if (player != null) {
                    BlockChangeCallback.EVENT.invoker().changeBlock(context.getLevel(), pos, oldState, state, be, be, player);
                } else {
                    BlockChangeCallback.EVENT.invoker().changeBlock(context.getLevel(), pos, oldState, state, be, be, Sources.FIRE);
                }
            } else {
                if (player != null) {
                    BlockPlaceCallback.EVENT.invoker().place(world, pos, state, be, Sources.FIRE, player);
                } else {
                    BlockPlaceCallback.EVENT.invoker().place(world, pos, state, be, Sources.FIRE);
                }
            }
        } catch (Throwable t) {
            Guard.report("FlintAndSteelItemMixin", t);
        }
        return original.call(instance, pos, state, flags);
    }
}
