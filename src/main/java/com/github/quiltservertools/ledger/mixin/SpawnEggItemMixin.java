package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.EntitySpawnCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(SpawnEggItem.class)
public abstract class SpawnEggItemMixin {
    @Inject(method = "spawnOffspringFromSpawnEgg", at = @At("RETURN"))
    private static void ledgerLogSpawnEggOffspring(Player player, Mob parent, EntityType<? extends Mob> entityType, ServerLevel level, Vec3 pos, ItemStack stack, CallbackInfoReturnable<Optional<Mob>> cir) {
        try {
            cir.getReturnValue().ifPresent(mob -> EntitySpawnCallback.EVENT.invoker().spawn(level, mob, player, Sources.PLAYER));
        } catch (Throwable t) {
            Guard.report("SpawnEggItemMixin", t);
        }
    }
}
