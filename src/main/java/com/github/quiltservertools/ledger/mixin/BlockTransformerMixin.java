package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.BlockTransformer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockTransformer.class)
public abstract class BlockTransformerMixin {
    @WrapOperation(
            method = {
                    "transformBlock(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;",
                    "transformBlock(Lnet/minecraft/world/item/context/UseOnContext;Lnet/minecraft/core/Holder;)Lnet/minecraft/world/InteractionResult;"
            },
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z")
    )
    private boolean ledger$logBlockTransform(Level world, BlockPos pos, BlockState newState, int flags, Operation<Boolean> original, @Local(argsOnly = true) UseOnContext context) {
        BlockState oldState = null;
        try {
            oldState = world.getBlockState(pos);
        } catch (Throwable t) {
            Guard.report("BlockTransformerMixin", t);
        }
        boolean changed = original.call(world, pos, newState, flags);
        if (changed && oldState != null) {
            try {
                Player player = context.getPlayer();
                if (player != null) {
                    BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, oldState, newState, null, null, player);
                } else {
                    BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, oldState, newState, null, null, Sources.INTERACT);
                }
            } catch (Throwable t) {
                Guard.report("BlockTransformerMixin", t);
            }
        }
        return changed;
    }
}
