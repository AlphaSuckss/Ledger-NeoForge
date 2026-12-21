package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Ravager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Ravager.class)
public abstract class RavagerEntityMixin {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"))
    public boolean logRavagerBreakingLeaves(ServerLevel instance, BlockPos pos, boolean dropBlock, Entity breaker, Operation<Boolean> original) {
        try {
            var world = ((Ravager) (Object) this).level();
            BlockBreakCallback.EVENT.invoker().breakBlock(world, pos, world.getBlockState(pos), world.getBlockEntity(pos), BuiltInRegistries.ENTITY_TYPE.getKey(((Ravager) (Object) this).getType()).getPath());
        } catch (Throwable t) {
            Guard.report("RavagerEntityMixin", t);
        }
        return original.call(instance, pos, dropBlock, breaker);
    }
}
