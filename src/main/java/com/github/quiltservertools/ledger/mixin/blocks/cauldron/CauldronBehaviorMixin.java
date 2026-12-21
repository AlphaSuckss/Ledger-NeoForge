package com.github.quiltservertools.ledger.mixin.blocks.cauldron;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractCauldronBlock.class)
public abstract class CauldronBehaviorMixin {
    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/cauldron/CauldronInteraction;interact(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/ItemInteractionResult;"))
    private ItemInteractionResult ledgerLogCauldronInteraction(CauldronInteraction interaction, BlockState state, Level world, BlockPos pos,
                                                              Player player, InteractionHand hand, ItemStack stack, Operation<ItemInteractionResult> original) {
        Item item = null;
        try {
            item = stack.getItem();
        } catch (Throwable t) {
            Guard.report("CauldronBehaviorMixin", t);
        }
        ItemInteractionResult result = original.call(interaction, state, world, pos, player, hand, stack);
        if (item == null) {
            return result;
        }
        try {
            if (world.isClientSide()) {
                return result;
            }
            BlockState newState = world.getBlockState(pos);
            if (newState == state) {
                return result;
            }
            if (item == Items.BUCKET && newState.is(Blocks.CAULDRON)) {
                ledgerLogCauldronChange(world, pos, state, newState, Sources.DRAIN, player);
            } else if (item == Items.WATER_BUCKET || item == Items.LAVA_BUCKET || item == Items.POWDER_SNOW_BUCKET || item == Items.POTION) {
                ledgerLogCauldronChange(world, pos, state, newState, Sources.FILL, player);
            }
        } catch (Throwable t) {
            Guard.report("CauldronBehaviorMixin", t);
        }
        return result;
    }

    private static void ledgerLogCauldronChange(Level world, BlockPos pos, BlockState oldState, BlockState newState, String source, Player player) {
        BlockChangeCallback.EVENT.invoker().changeBlock(
                world,
                pos,
                oldState,
                newState,
                null,
                null,
                source,
                player);
    }
}
