package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net/minecraft/core/dispenser/DispenseItemBehavior$5")
public abstract class BucketDispenserBehaviorMixin extends DefaultDispenseItemBehavior {

    @WrapOperation(
            method = "execute",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/BucketPickup;pickupBlock(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/item/ItemStack;"
            )
    )
    private ItemStack logFluidPickup(BucketPickup pickup, LivingEntity player, LevelAccessor access, BlockPos pos, BlockState blockState, Operation<ItemStack> original) {
        BlockEntity oldBlockEntity = null;
        try {
            oldBlockEntity = access.getBlockEntity(pos);
        } catch (Throwable t) {
            Guard.report("BucketDispenserBehaviorMixin", t);
        }
        ItemStack result = original.call(pickup, player, access, pos, blockState);
        try {
            if (!result.isEmpty() && access instanceof Level world) {
                BlockState newState = world.getBlockState(pos);
                if (blockState.liquid() || blockState.is(Blocks.POWDER_SNOW) || newState.isAir()) {
                    BlockBreakCallback.EVENT.invoker().breakBlock(world, pos, blockState, oldBlockEntity, LoggingContext.automatedSource());
                } else {
                    BlockChangeCallback.EVENT.invoker().changeBlock(
                            world,
                            pos,
                            blockState,
                            newState,
                            oldBlockEntity,
                            world.getBlockEntity(pos),
                            LoggingContext.automatedSource()
                    );
                }
            }
        } catch (Throwable t) {
            Guard.report("BucketDispenserBehaviorMixin", t);
        }
        return result;
    }
}
