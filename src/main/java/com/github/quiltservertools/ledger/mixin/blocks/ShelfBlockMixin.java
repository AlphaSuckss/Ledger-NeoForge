package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.ItemInsertCallback;
import com.github.quiltservertools.ledger.callbacks.ItemRemoveCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ShelfBlock.class)
public abstract class ShelfBlockMixin {
    @WrapOperation(method = "swapSingleItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/ShelfBlockEntity;swapItemNoUpdate(ILnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack ledger$logSingleSwap(ShelfBlockEntity shelf, int slot, ItemStack inserted, Operation<ItemStack> original, ItemStack stack, Player player) {
        ItemStack insertedCopy = null;
        try {
            insertedCopy = inserted.copy();
        } catch (Throwable t) {
            Guard.report("ShelfBlockMixin", t);
        }
        ItemStack removed = original.call(shelf, slot, inserted);
        ledger$log(shelf, insertedCopy, removed, player);
        return removed;
    }

    @WrapOperation(method = "swapHotbar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/ShelfBlockEntity;swapItemNoUpdate(ILnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack ledger$logHotbarSwap(ShelfBlockEntity shelf, int slot, ItemStack inserted, Operation<ItemStack> original, Level level, BlockPos pos, Inventory inventory) {
        ItemStack insertedCopy = null;
        try {
            insertedCopy = inserted.copy();
        } catch (Throwable t) {
            Guard.report("ShelfBlockMixin", t);
        }
        ItemStack removed = original.call(shelf, slot, inserted);
        ledger$log(shelf, insertedCopy, removed, inventory.player);
        return removed;
    }

    @Unique
    private static void ledger$log(ShelfBlockEntity shelf, ItemStack inserted, ItemStack removed, Player player) {
        try {
            if (inserted == null || removed == null || !(shelf.getLevel() instanceof ServerLevel level)) {
                return;
            }
            ServerPlayer serverPlayer = player instanceof ServerPlayer sp ? sp : null;
            if (!removed.isEmpty()) {
                ItemRemoveCallback.EVENT.invoker().remove(removed.copy(), shelf.getBlockPos(), level, Sources.PLAYER, serverPlayer);
            }
            if (!inserted.isEmpty()) {
                ItemInsertCallback.EVENT.invoker().insert(inserted, shelf.getBlockPos(), level, Sources.PLAYER, serverPlayer);
            }
        } catch (Throwable t) {
            Guard.report("ShelfBlockMixin", t);
        }
    }
}
