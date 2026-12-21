package com.github.quiltservertools.ledger.mixin.compat.forge;

import com.github.quiltservertools.ledger.compat.FakePlayerCompat;
import com.github.quiltservertools.ledger.utility.Guard;
import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class FakePlayerMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void ledger$registerPlayer(MinecraftServer server, ServerLevel level, GameProfile profile, ClientInformation information, CallbackInfo ci) {
        try {
            FakePlayerCompat.register((ServerPlayer) (Object) this);
        } catch (Throwable t) {
            Guard.report("FakePlayerMixin", t);
        }
    }
}
