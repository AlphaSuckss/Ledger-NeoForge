package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AnvilMenu.class)
public abstract class AnvilScreenHandlerMixin {
    @Inject(method = "lambda$onTake$2",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private static void ledgerLogAnvilBreak(Player player, float breakChance, Level world, BlockPos pos, CallbackInfo ci) {
        try {
            BlockBreakCallback.EVENT.invoker().breakBlock(
                    world,
                    pos,
                    world.getBlockState(pos),
                    null,
                    Sources.DECAY,
                    player);
        } catch (Throwable t) {
            Guard.report("AnvilScreenHandlerMixin", t);
        }
    }

    @WrapOperation(method = "lambda$onTake$2",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private static boolean ledgerLogAnvilChange(Level instance, BlockPos blockPos, BlockState newBlockState, int flags, Operation<Boolean> original, Player player, float breakChance, Level world, BlockPos pos) {
        try {
            BlockChangeCallback.EVENT.invoker().changeBlock(
                    world,
                    pos,
                    world.getBlockState(pos),
                    newBlockState,
                    world.getBlockEntity(pos),
                    null,
                    Sources.DECAY,
                    player);
        } catch (Throwable t) {
            Guard.report("AnvilScreenHandlerMixin", t);
        }
        return original.call(instance, blockPos, newBlockState, flags);
    }
}
