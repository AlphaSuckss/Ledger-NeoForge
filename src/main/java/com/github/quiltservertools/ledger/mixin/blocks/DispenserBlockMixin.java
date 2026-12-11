package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.utility.DispenserLogging;
import com.github.quiltservertools.ledger.utility.DispenserSnapshot;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DropperBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({DispenserBlock.class, DropperBlock.class})
public abstract class DispenserBlockMixin {
    @WrapOperation(
            method = "dispenseFrom",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/dispenser/DispenseItemBehavior;dispense(Lnet/minecraft/core/dispenser/BlockSource;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"
            )
    )
    private ItemStack ledgerLogDispense(DispenseItemBehavior behavior, BlockSource source, ItemStack stack, Operation<ItemStack> original) {
        if (!LoggingContext.dispensers() || LoggingContext.getDispensing()) {
            return original.call(behavior, source, stack);
        }

        DispenserSnapshot snapshot = DispenserLogging.before(source);
        LoggingContext.setDispensing(true);
        LoggingContext.setDispenserHandled(false);
        ItemStack result;
        try {
            result = original.call(behavior, source, stack);
        } finally {
            LoggingContext.setDispensing(false);
        }
        DispenserLogging.after(source, snapshot, stack, result, LoggingContext.getDispenserHandled());
        return result;
    }
}
