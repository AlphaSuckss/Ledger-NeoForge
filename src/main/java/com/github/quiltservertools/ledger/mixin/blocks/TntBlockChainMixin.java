package com.github.quiltservertools.ledger.mixin.blocks;

import com.github.quiltservertools.ledger.utility.ExplosionAttribution;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.TntBlock;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TntBlock.class)
public abstract class TntBlockChainMixin {
    @WrapMethod(method = "wasExploded")
    private void ledger$attribute(ServerLevel level, BlockPos pos, Explosion explosion, Operation<Void> original) {
        try {
            ExplosionAttribution.startChain(explosion);
        } catch (Throwable t) {
            Guard.report("TntBlockChainMixin", t);
        }
        try {
            original.call(level, pos, explosion);
        } finally {
            ExplosionAttribution.stopChain();
        }
    }
}
