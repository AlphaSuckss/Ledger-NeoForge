package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ButtonBlock.class, LeverBlock.class})
public abstract class RedstoneTouchMixin {
    @Inject(method = "use", at = @At("HEAD"))
    private void ledgerRecordRedstoneTouch(BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        try {
            if (!world.isClientSide && LoggingContext.pistons()) {
                LoggingContext.recordRedstoneTouch(player, world, pos);
            }
        } catch (Throwable t) {
            Guard.report("RedstoneTouchMixin", t);
        }
    }
}
