package com.github.quiltservertools.ledger.mixin.compat.create;

import com.github.quiltservertools.ledger.compat.create.CreateCompat;
import com.github.quiltservertools.ledger.utility.Guard;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntityTicker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(SmartBlockEntityTicker.class)
public abstract class SmartBlockEntityTickerMixin {
    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void ledger$pushMachine(Level level, BlockPos pos, BlockState state, BlockEntity blockEntity, CallbackInfo ci) {
        try {
            if (!level.isClientSide) {
                CreateCompat.pushBlockEntity(blockEntity);
            }
        } catch (Throwable t) {
            Guard.report("SmartBlockEntityTickerMixin", t);
        }
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private void ledger$popMachine(Level level, BlockPos pos, BlockState state, BlockEntity blockEntity, CallbackInfo ci) {
        try {
            if (!level.isClientSide) {
                CreateCompat.popBlockEntity(blockEntity);
            }
        } catch (Throwable t) {
            Guard.report("SmartBlockEntityTickerMixin", t);
        }
    }
}
