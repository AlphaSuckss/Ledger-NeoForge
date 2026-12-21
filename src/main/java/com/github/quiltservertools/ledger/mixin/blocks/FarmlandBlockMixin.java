package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.github.quiltservertools.ledger.utility.Sources;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FarmlandBlock.class)
public abstract class FarmlandBlockMixin {

    @Inject(method = "turnToDirt", at = @At("HEAD"))
    private static void logSetToDirt(Entity entity, BlockState blockState, Level world, BlockPos pos, CallbackInfo ci) {
        try {
            if (world.isClientSide()) return;
            if (entity == null) {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, blockState, Blocks.DIRT.defaultBlockState(), null, null, Sources.DRY);
                return;
            }
            if (!LoggingContext.farmlandTrample()) return;
            Player player = entity instanceof Player entityPlayer ? entityPlayer : entity.getControllingPassenger() instanceof Player rider ? rider : null;
            if (player != null) {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, blockState, Blocks.DIRT.defaultBlockState(), null, null, Sources.TRAMPLE, player);
            } else {
                BlockChangeCallback.EVENT.invoker().changeBlock(world, pos, blockState, Blocks.DIRT.defaultBlockState(), null, null, Sources.TRAMPLE);
            }
        } catch (Throwable t) {
            Guard.report("FarmlandBlockMixin", t);
        }
    }
}
