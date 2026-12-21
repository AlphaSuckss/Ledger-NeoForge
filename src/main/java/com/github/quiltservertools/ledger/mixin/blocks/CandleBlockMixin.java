package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractCandleBlock.class)
public abstract class CandleBlockMixin {

    @Shadow
    @Final
    public static BooleanProperty LIT;

    @Inject(method = "extinguish", at = @At(value = "RETURN"))
    private static void ledgerLogCandleExtinguish(Player player, BlockState state, LevelAccessor worldAccess, BlockPos pos, CallbackInfo ci) {
        try {
            if (worldAccess instanceof Level world) {
                BlockChangeCallback.EVENT.invoker().changeBlock(
                        world,
                        pos,
                        state,
                        state.setValue(LIT, !state.getValue(LIT)),
                        null,
                        null,
                        Sources.EXTINGUISH, player);
            }
        } catch (Throwable t) {
            Guard.report("CandleBlockMixin", t);
        }
    }

    @WrapOperation(method = "onProjectileHit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/AbstractCandleBlock;setLit(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Z)V"))
    private void ledgerLogCandleLit(LevelAccessor access, BlockState state, BlockPos pos, boolean lit, Operation<Void> original) {
        BlockState oldState = null;
        try {
            oldState = access.getBlockState(pos);
        } catch (Throwable t) {
            Guard.report("CandleBlockMixin", t);
        }
        original.call(access, state, pos, lit);
        if (oldState == null) return;
        try {
            BlockState newState = access.getBlockState(pos);
            if (access instanceof Level world && oldState != newState) {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, oldState, newState, null, null, Sources.FIRE);
            }
        } catch (Throwable t) {
            Guard.report("CandleBlockMixin", t);
        }
    }
}
