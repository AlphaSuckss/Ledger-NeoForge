package com.github.quiltservertools.ledger.mixin.entities;

import com.github.quiltservertools.ledger.callbacks.EntitySpawnCallback;
import com.github.quiltservertools.ledger.utility.Sources;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityType.class)
public abstract class EntityTypeSpawnMixin {
    @Inject(
            method = "spawn(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/EntitySpawnReason;ZZ)Lnet/minecraft/world/entity/Entity;",
            at = @At("RETURN")
    )
    private void ledgerLogSpawnEgg(ServerLevel level, ItemStack stack, LivingEntity owner, BlockPos pos, EntitySpawnReason spawnType, boolean shouldOffsetY, boolean shouldOffsetYMore, CallbackInfoReturnable<Entity> cir) {
        Entity entity = cir.getReturnValue();
        if (entity == null) return;

        Player player = owner instanceof Player p ? p : null;
        if (spawnType == EntitySpawnReason.SPAWN_ITEM_USE) {
            EntitySpawnCallback.EVENT.invoker().spawn(level, entity, player, player != null ? Sources.PLAYER : Sources.UNKNOWN);
        } else if (spawnType == EntitySpawnReason.DISPENSER) {
            EntitySpawnCallback.EVENT.invoker().spawn(level, entity, null, Sources.DISPENSER);
        }
    }
}
