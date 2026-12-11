package com.github.quiltservertools.ledger.mixin.entities;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Entity.class)
public interface EntityDataInvoker {

    @Invoker("readAdditionalSaveData")
    void ledger$readAdditionalSaveData(ValueInput input);

}
