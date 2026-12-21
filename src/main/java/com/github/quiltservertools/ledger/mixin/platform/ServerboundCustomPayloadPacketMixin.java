package com.github.quiltservertools.ledger.mixin.platform;

import com.github.quiltservertools.ledger.network.Networking;
import com.github.quiltservertools.ledger.utility.Guard;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerboundCustomPayloadPacket.class)
public abstract class ServerboundCustomPayloadPacketMixin {
    @Inject(method = "readPayload", at = @At("HEAD"), cancellable = true)
    private static void ledger$readPayload(ResourceLocation id, FriendlyByteBuf buf, CallbackInfoReturnable<CustomPacketPayload> cir) {
        try {
            CustomPacketPayload payload = Networking.read(id, buf);
            if (payload != null) {
                cir.setReturnValue(payload);
            }
        } catch (Throwable t) {
            Guard.report("ServerboundCustomPayloadPacketMixin", t);
        }
    }
}
