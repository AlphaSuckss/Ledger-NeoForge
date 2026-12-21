package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.utility.ExplosionAttribution;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BedBlock.class)
public abstract class BedBlockExplosionMixin {
    @WrapMethod(method = "destroyOnUse")
    private InteractionResult ledger$attribute(BlockState state, Level world, BlockPos pos, Player player, Operation<InteractionResult> original) {
        try {
            ExplosionAttribution.startBlockExplosion(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), player);
        } catch (Throwable t) {
            Guard.report("BedBlockExplosionMixin", t);
        }
        try {
            return original.call(state, world, pos, player);
        } finally {
            ExplosionAttribution.stopBlockExplosion();
        }
    }
}
