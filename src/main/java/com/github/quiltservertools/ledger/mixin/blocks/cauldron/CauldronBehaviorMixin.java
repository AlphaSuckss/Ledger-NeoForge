package com.github.quiltservertools.ledger.mixin.blocks.cauldron;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractCauldronBlock.class)
public abstract class CauldronBehaviorMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/cauldron/CauldronInteraction;interact(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult ledgerLogCauldronInteraction(CauldronInteraction interaction, BlockState state, Level world, BlockPos pos,
                                                           Player player, InteractionHand hand, ItemStack stack, Operation<InteractionResult> original) {
        BlockState oldState = null;
        try {
            oldState = world.getBlockState(pos);
        } catch (Throwable t) {
            Guard.report("CauldronBehaviorMixin", t);
        }
        InteractionResult result = original.call(interaction, state, world, pos, player, hand, stack);
        if (oldState != null) {
            try {
                BlockState newState = world.getBlockState(pos);
                if (!world.isClientSide && oldState != newState && !ledger$isLowered(oldState, newState)) {
                    BlockChangeCallback.EVENT.invoker().changeBlock(
                            world,
                            pos,
                            oldState,
                            newState,
                            null,
                            null,
                            newState.is(Blocks.CAULDRON) ? Sources.DRAIN : Sources.FILL,
                            player);
                }
            } catch (Throwable t) {
                Guard.report("CauldronBehaviorMixin", t);
            }
        }
        return result;
    }

    @Unique
    private static boolean ledger$isLowered(BlockState oldState, BlockState newState) {
        if (!(oldState.getBlock() instanceof LayeredCauldronBlock)) return false;
        int oldLevel = oldState.getValue(LayeredCauldronBlock.LEVEL);
        if (newState.is(oldState.getBlock())) return newState.getValue(LayeredCauldronBlock.LEVEL) < oldLevel;
        return oldLevel == 1 && newState.is(Blocks.CAULDRON);
    }
}
