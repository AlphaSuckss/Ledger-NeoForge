package com.github.quiltservertools.ledger.mixin.preview;

import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerEntity.class)
public interface EntityTrackerEntryAccessor {

    @Accessor
    Entity getEntity();

}
