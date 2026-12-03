package com.github.quiltservertools.ledger.mixin.platform;

import com.github.quiltservertools.ledger.platform.ServerTranslations;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @ModifyVariable(
            method = "sendSystemMessage(Lnet/minecraft/network/chat/Component;Z)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private Component ledger$translate(Component message) {
        return ServerTranslations.translate(message, (ServerPlayer) (Object) this);
    }
}
