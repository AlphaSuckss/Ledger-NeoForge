package com.github.quiltservertools.ledger.mixin.blocks.lectern;

import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.PlayerLecternHook;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.LecternMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public class ScreenHandlerMixin {
    @Inject(method = "removed", at = @At(value = "HEAD"))
    public void onClosed(Player player, CallbackInfo ci) {
        try {
            if (player.containerMenu instanceof LecternMenu) {
                PlayerLecternHook.getActiveHandlers().remove(player);
            }
        } catch (Throwable t) {
            Guard.report("ScreenHandlerMixin", t);
        }
    }
}
