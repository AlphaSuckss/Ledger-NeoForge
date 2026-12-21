package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AxeItem.class)
public abstract class AxeItemMixin {
    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    public boolean logAxeUsage(Level instance, BlockPos blockPos, BlockState newState, int flags, Operation<Boolean> original, UseOnContext context) {
        try {
            Level world = context.getLevel();
            BlockPos pos = context.getClickedPos();
            BlockState oldState = world.getBlockState(pos);
            Player player = context.getPlayer();
            if (player != null) {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, oldState, newState, null, null, player);
            } else {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, oldState, newState, null, null, Sources.INTERACT);
            }
        } catch (Throwable t) {
            Guard.report("AxeItemMixin", t);
        }
        return original.call(instance, blockPos, newState, flags);
    }
}
