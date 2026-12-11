package com.github.quiltservertools.ledger.mixin.compat.create;

import com.github.quiltservertools.ledger.compat.create.CreateCompat;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(AbstractContraptionEntity.class)
public abstract class AbstractContraptionEntityMixin {
    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void ledger$pushContraption(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!self.level().isClientSide) {
            BlockPos controller = this instanceof ControlledContraptionEntityAccessor accessor ? accessor.ledger$getControllerPos() : null;
            CreateCompat.pushEntity(self, controller);
        }
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private void ledger$popContraption(CallbackInfo ci) {
        if (!((Entity) (Object) this).level().isClientSide) {
            CreateCompat.pop();
        }
    }
}
