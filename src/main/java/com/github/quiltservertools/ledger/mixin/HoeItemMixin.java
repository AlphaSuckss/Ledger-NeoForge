package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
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
    // These unmapped methods are lambda expressions used by the game for hoe uses
    // NeoForge: its patch adds a lambda in useOn, so these are $2 and $3 instead of the vanilla $1 and $2
    @Inject(method = "lambda$changeIntoState$2(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/item/context/UseOnContext;)V", at = @At("HEAD"))
    private static void logHoeInteraction(BlockState state, UseOnContext context, CallbackInfo ci) {
        log(state, context);
    }

    @Inject(method = "lambda$changeIntoStateAndDropItem$3(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/ItemLike;Lnet/minecraft/world/item/context/UseOnContext;)V", at = @At("HEAD"))
    private static void logHoeInteraction(BlockState state, ItemLike itemConvertible, UseOnContext context, CallbackInfo ci) {
        log(state, context);
    }

    private static void log(BlockState state, UseOnContext context) {
        var player = context.getPlayer();
        if (player != null) {
            BlockChangeCallback.EVENT.invoker().changeBlock(context.getLevel(), context.getClickedPos(), context.getLevel().getBlockState(context.getClickedPos()), state, null, null, player);
        } else {
            BlockChangeCallback.EVENT.invoker().changeBlock(context.getLevel(), context.getClickedPos(), context.getLevel().getBlockState(context.getClickedPos()), state, null, null, Sources.INTERACT);
        }
    }
}
