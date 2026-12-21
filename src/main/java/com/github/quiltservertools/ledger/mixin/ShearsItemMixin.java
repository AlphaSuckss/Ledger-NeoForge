package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.EntityModifyCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.NbtUtilsKt;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.coppergolem.CopperGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.IForgeShearable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(ShearsItem.class)
public abstract class ShearsItemMixin {
    @WrapOperation(method = "interactLivingEntity", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/common/IForgeShearable;onSheared(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;I)Ljava/util/List;"))
    private List<ItemStack> ledgerLogShear(IForgeShearable target, Player player, ItemStack item, Level level, BlockPos pos, int fortune, Operation<List<ItemStack>> original, @Local(argsOnly = true) LivingEntity entity) {
        if (level.isClientSide() || !(entity instanceof Sheep || entity instanceof SnowGolem || entity instanceof CopperGolem)) {
            return original.call(target, player, item, level, pos, fortune);
        }
        CompoundTag oldEntityTags = null;
        try {
            oldEntityTags = NbtUtilsKt.saveTag(entity);
        } catch (Throwable t) {
            Guard.report("ShearsItemMixin", t);
        }
        List<ItemStack> drops = original.call(target, player, item, level, pos, fortune);
        if (oldEntityTags != null) {
            try {
                EntityModifyCallback.EVENT.invoker().modify(player.level(), entity.blockPosition(), oldEntityTags, entity, null, player, Sources.SHEAR);
            } catch (Throwable t) {
                Guard.report("ShearsItemMixin", t);
            }
        }
        return drops;
    }
}
