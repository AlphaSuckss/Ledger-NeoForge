package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.BlockBreakCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnderDragon.class)
public abstract class EnderDragonEntityMixin {
    @Inject(method = "checkWalls", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private void logEnderDragonBreakingBlocks(AABB box, CallbackInfoReturnable<Boolean> cir, @Local BlockPos blockPos) {
        try {
            EnderDragon entity = (EnderDragon) (Object) this;
            Level world = entity.getCommandSenderWorld();
            BlockBreakCallback.EVENT.invoker().breakBlock(world, blockPos, world.getBlockState(blockPos), world.getBlockEntity(blockPos), BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath());
        } catch (Throwable t) {
            Guard.report("EnderDragonEntityMixin", t);
        }
    }
}
