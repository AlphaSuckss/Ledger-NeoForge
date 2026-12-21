package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.utility.ExplosionAttribution;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.SourceNamed;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PrimedTnt.class)
public abstract class PrimedTntEntityMixin implements SourceNamed {
    @Unique
    private String ledgerSource;

    @Unique
    @Nullable
    @Override
    public String getLedgerSource() {
        return ledgerSource;
    }

    @Unique
    @Override
    public void setLedgerSource(@Nullable String source) {
        this.ledgerSource = source;
    }

    @Inject(method = "<init>(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/entity/LivingEntity;)V", at = @At("RETURN"))
    private void ledgerTrackUnownedTnt(Level level, double x, double y, double z, LivingEntity owner, CallbackInfo ci) {
        if (owner == null) {
            try {
                this.ledgerSource = ExplosionAttribution.sourceForUnownedTnt();
            } catch (Throwable t) {
                Guard.report("PrimedTntEntityMixin", t);
            }
        }
    }
}
