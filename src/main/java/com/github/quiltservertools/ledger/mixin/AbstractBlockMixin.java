package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.utility.ExplosionAttribution;
import com.github.quiltservertools.ledger.utility.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiConsumer;

@Mixin(BlockBehaviour.class)
public abstract class AbstractBlockMixin {
    @Inject(
            method = "onExplosionHit",
            at = @At(
                    value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;onBlockExploded(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/Explosion;)V",
                    remap = false
            )
    )
    private void ledgerBlockExplodeCallback(BlockState blockState, Level world, BlockPos blockPos, Explosion explosion, BiConsumer<ItemStack, BlockPos> biConsumer, CallbackInfo ci) {
        try {
            BlockBreakCallback.EVENT.invoker().breakBlock(
                    world,
                    blockPos,
                    blockState,
                    world.getBlockEntity(blockPos),
                    ExplosionAttribution.source(explosion),
                    ExplosionAttribution.player(explosion)
            );
        } catch (Throwable t) {
            Guard.report("AbstractBlockMixin", t);
        }
    }
}
