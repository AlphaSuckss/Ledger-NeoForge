package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.actionutils.RollbackManager;
import com.github.quiltservertools.ledger.utility.Guard;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @Shadow
    private int emptyTicks;

    @Inject(method = "tickServer", at = @At("HEAD"))
    private void ledgerStayAwakeDuringRollback(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        try {
            if (RollbackManager.isBusy()) {
                this.emptyTicks = 0;
            }
        } catch (Throwable t) {
            Guard.report("MinecraftServerMixin", t);
        }
    }
}
