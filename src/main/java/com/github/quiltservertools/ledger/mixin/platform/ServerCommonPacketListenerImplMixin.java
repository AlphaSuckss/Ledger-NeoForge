package com.github.quiltservertools.ledger.mixin.platform;

import com.github.quiltservertools.ledger.network.Networking;
import com.github.quiltservertools.ledger.utility.Guard;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerCommonPacketListenerImplMixin {
    @Inject(method = "handleCustomPayload", at = @At("HEAD"), cancellable = true)
    private void ledger$handleCustomPayload(ServerboundCustomPayloadPacket packet, CallbackInfo ci) {
        try {
            if ((Object) this instanceof ServerGamePacketListenerImpl game && Networking.receive(packet.payload(), game.player)) {
                ci.cancel();
            }
        } catch (Throwable t) {
            Guard.report("ServerCommonPacketListenerImplMixin", t);
        }
    }
}
