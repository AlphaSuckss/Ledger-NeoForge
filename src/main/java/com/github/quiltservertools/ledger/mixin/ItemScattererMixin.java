package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.actionutils.LocationalInventory;
import com.github.quiltservertools.ledger.callbacks.ItemRemoveCallback;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Containers.class)
public abstract class ItemScattererMixin {

    @WrapOperation(
            method = "dropContents(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/Container;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/Container;getItem(I)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack ledgerTrackContainerBreakRemove(Container instance, int slot, Operation<ItemStack> original, Level world, double x, double y, double z, Container inventory) {
        ItemStack stack = original.call(instance, slot);

        if (!stack.isEmpty() && inventory instanceof LocationalInventory locationalInventory) {
            ItemRemoveCallback.EVENT.invoker().remove(stack, locationalInventory.getLocation(), (ServerLevel) world, Sources.BROKE, null);
        }
        return stack;
    }
}
