package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(HoneycombItem.class)
public abstract class HoneycombItemMixin {
    @WrapOperation(method = "lambda$useOn$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private static boolean logCopperWaxing(Level instance, BlockPos blockPos, BlockState newState, int flags, Operation<Boolean> original, UseOnContext context, BlockPos pos, Level world, BlockState state) {
        try {
            BlockState oldState = world.getBlockState(pos);
            Player player = context.getPlayer();
            if (player == null) {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, oldState, newState, null, null, Sources.INTERACT);
            } else {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, oldState, newState, null, null, player);
            }
        } catch (Throwable t) {
            Guard.report("HoneycombItemMixin", t);
        }
        return original.call(instance, blockPos, newState, flags);
    }
}
