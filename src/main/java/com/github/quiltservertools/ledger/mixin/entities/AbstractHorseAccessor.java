package com.github.quiltservertools.ledger.mixin.entities;

import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractHorse.class)
public interface AbstractHorseAccessor {

    @Accessor("owner")
    void ledger$setOwner(EntityReference<LivingEntity> owner);

}
