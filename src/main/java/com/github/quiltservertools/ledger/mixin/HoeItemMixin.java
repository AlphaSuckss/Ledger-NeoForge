package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HoeItem.class)
public abstract class HoeItemMixin {
    @Inject(method = "lambda$changeIntoState$3(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/item/context/UseOnContext;)V", at = @At("HEAD"), remap = false)
    private static void logHoeInteraction(BlockState state, UseOnContext context, CallbackInfo ci) {
        log(state, context);
    }

    @Inject(method = "lambda$changeIntoStateAndDropItem$4(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/ItemLike;Lnet/minecraft/world/item/context/UseOnContext;)V", at = @At("HEAD"), remap = false)
    private static void logHoeInteraction(BlockState state, ItemLike itemConvertible, UseOnContext context, CallbackInfo ci) {
        log(state, context);
    }

    private static void log(BlockState state, UseOnContext context) {
        try {
            var player = context.getPlayer();
            if (player != null) {
                BlockChangeCallback.EVENT.invoker().changeBlock(context.getLevel(), context.getClickedPos(), context.getLevel().getBlockState(context.getClickedPos()), state, null, null, player);
            } else {
                BlockChangeCallback.EVENT.invoker().changeBlock(context.getLevel(), context.getClickedPos(), context.getLevel().getBlockState(context.getClickedPos()), state, null, null, Sources.INTERACT);
            }
        } catch (Throwable t) {
            Guard.report("HoeItemMixin", t);
        }
    }
}
