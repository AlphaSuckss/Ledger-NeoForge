package com.github.quiltservertools.ledger.mixin.compat.forge;

import com.github.quiltservertools.ledger.compat.FakePlayerCompat;
import com.github.quiltservertools.ledger.utility.Guard;
import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FakePlayer.class, remap = false)
public abstract class FakePlayerMixin {
    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void ledger$registerFakePlayer(ServerLevel level, GameProfile profile, CallbackInfo ci) {
        try {
            FakePlayerCompat.register((FakePlayer) (Object) this);
        } catch (Throwable t) {
            Guard.report("FakePlayerMixin", t);
        }
    }
}
