package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.callbacks.EntitySpawnCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WeatheringCopperGolemStatueBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WeatheringCopperGolemStatueBlock.class)
public abstract class OxidizableCopperGolemStatueBlockMixin {
    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean ledger$logReanimate(Level instance, Entity entity, Operation<Boolean> original, ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        boolean added = original.call(instance, entity);
        if (added && !instance.isClientSide()) {
            try {
                EntitySpawnCallback.EVENT.invoker().spawn(instance, entity, player, Sources.REANIMATE);
            } catch (Throwable t) {
                Guard.report("OxidizableCopperGolemStatueBlockMixin", t);
            }
        }
        return added;
    }

    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean ledger$logStatueRemoval(Level instance, BlockPos blockPos, boolean isMoving, Operation<Boolean> original, ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        BlockEntity blockEntity = null;
        try {
            blockEntity = instance.getBlockEntity(blockPos);
        } catch (Throwable t) {
            Guard.report("OxidizableCopperGolemStatueBlockMixin", t);
        }
        boolean removed = original.call(instance, blockPos, isMoving);
        if (removed && !instance.isClientSide()) {
            try {
                BlockBreakCallback.EVENT.invoker().breakBlock(instance, blockPos, state, blockEntity, Sources.REANIMATE, player);
            } catch (Throwable t) {
                Guard.report("OxidizableCopperGolemStatueBlockMixin", t);
            }
        }
        return removed;
    }
}
