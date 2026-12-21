package com.github.quiltservertools.ledger.mixin.compat.create;

import com.github.quiltservertools.ledger.compat.create.CreateCompat;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Pseudo
@Mixin(targets = "com.simibubi.create.foundation.utility.BlockHelper", remap = false)
public abstract class BlockHelperMixin {
    @Inject(method = "destroyBlockAs", at = @At("HEAD"), require = 0)
    private static void ledger$snapshotDestroyed(
            Level level,
            BlockPos pos,
            Player player,
            ItemStack usedTool,
            float effectChance,
            Consumer<ItemStack> droppedItemCallback,
            CallbackInfo ci,
            @Share("ledgerDestroyed") LocalRef<Object> snapshot
    ) {
        try {
            snapshot.set(CreateCompat.snapshot(level, pos));
        } catch (Throwable t) {
            Guard.report("BlockHelperMixin", t);
        }
    }

    @Inject(method = "destroyBlockAs", at = @At("RETURN"), require = 0)
    private static void ledger$logDestroyed(
            Level level,
            BlockPos pos,
            Player player,
            ItemStack usedTool,
            float effectChance,
            Consumer<ItemStack> droppedItemCallback,
            CallbackInfo ci,
            @Share("ledgerDestroyed") LocalRef<Object> snapshot
    ) {
        try {
            CreateCompat.onDestroyed(level, snapshot.get(), player);
        } catch (Throwable t) {
            Guard.report("BlockHelperMixin", t);
        }
    }
}
